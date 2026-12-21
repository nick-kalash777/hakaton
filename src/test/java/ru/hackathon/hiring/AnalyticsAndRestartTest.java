package ru.hackathon.hiring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalyticsAndRestartTest extends ApiTestBase {

    @BeforeEach
    void completeProcess() {
        propose("V1", "K1");
        assertEquals(200, post(C1, "/applications/A1/accept").status());
        assertEquals(200, post(C1, "/applications/A1/confirm-offer").status());
        assertEquals(200, patch(RECRUITER, "/applications/A1/checklist/visa", "{\"completed\":true}").status());
        assertEquals(200, post(RECRUITER, "/applications/A1/start").status());
        propose("V1", "K2");
        assertEquals(200, post(C1, "/applications/A2/reject", "{\"reason\":\"Мало опыта\"}").status());
        propose("V2", "K3");
        assertEquals(200, post(RECRUITER, "/vacancies/V1/close").status());
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    void usesStableStatusAndRoleCodesUnderTurkishLocale() throws IOException {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            restartServer();
            assertEquals(200, post(C2, "/applications/A3/accept").status());
            assertEquals("offer_confirmed", post(C2, "/applications/A3/confirm-offer").text("/status"));
            var history = get(C2, "/applications/A3/history");
            assertEquals("recruiter", history.text("/0/actor_role"));
            assertEquals("offer_confirmed", history.text("/2/to_status"));
            assertEquals("1", get(C2, "/analytics/summary").text("/applications/offer_confirmed"));
            assertTrue(get(C2, "/vacancies/V2/applications/csv").body().contains("\"offer_confirmed\""));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void countsCurrentStatusesWithinVisibility() {
        assertEquals(parseJson("""
                {
                  "vacancies": {"open": 1, "closed": 1},
                  "applications": {"proposed": 1, "accepted": 0, "rejected": 1, "offer_confirmed": 0, "started": 1}
                }"""), get(RECRUITER, "/analytics/summary").json());

        assertEquals(parseJson("""
                {
                  "vacancies": {"open": 0, "closed": 1},
                  "applications": {"proposed": 0, "accepted": 0, "rejected": 1, "offer_confirmed": 0, "started": 1}
                }"""), get(C1, "/analytics/summary").json());

        assertEquals(parseJson("""
                {
                  "vacancies": {"open": 1, "closed": 0},
                  "applications": {"proposed": 1, "accepted": 0, "rejected": 0, "offer_confirmed": 0, "started": 0}
                }"""), get(C2, "/analytics/summary").json());
    }

    @Test
    void keepsAllDataAfterRestart() throws IOException {
        List<String> before = databaseSnapshot();
        var history = get(RECRUITER, "/applications/A1/history").json();
        var checklist = get(RECRUITER, "/applications/A1/checklist").json();

        restartServer();

        assertEquals(before, databaseSnapshot());
        assertEquals(history, get(RECRUITER, "/applications/A1/history").json());
        assertEquals(checklist, get(RECRUITER, "/applications/A1/checklist").json());
        assertEquals("closed", get(C1, "/vacancies/V1").text("/status"));
        assertEquals("V3", post(C1, "/vacancies", """
                {"title":"Аналитик","specialization":"BA","min_experience_years":1,"salary_budget_max":100000}""")
                .text("/vacancy_id"));
    }

    @Test
    void handlesConcurrentReadsAndWrites() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                final int index = i;
                tasks.add(() -> post(C2, "/vacancies", """
                        {"title":"Вакансия %d","specialization":"QA","min_experience_years":1,"salary_budget_max":100000}"""
                        .formatted(index)).status());
                tasks.add(() -> get(RECRUITER, "/analytics/summary").status());
            }
            for (Future<Integer> future : pool.invokeAll(tasks)) {
                int status = future.get();
                assertTrue(status == 200 || status == 201, "Unexpected status: " + status);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(6, get(RECRUITER, "/vacancies").json().size());
    }

    @Test
    void allowsOnlyOneConcurrentProposalForSamePair() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                tasks.add(() -> post(RECRUITER, "/applications",
                        "{\"vacancy_id\":\"V2\",\"candidate_id\":\"K1\"}").status());
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : pool.invokeAll(tasks)) {
                statuses.add(future.get());
            }
            assertEquals(1, statuses.stream().filter(s -> s == 201).count(), statuses::toString);
            assertEquals(5, statuses.stream().filter(s -> s == 409).count(), statuses::toString);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, rows("SELECT application_id FROM applications WHERE vacancy_id = 'V2' AND candidate_id = 'K1'").size());
    }

    private void propose(String vacancyId, String candidateId) {
        assertEquals(201, post(RECRUITER, "/applications",
                "{\"vacancy_id\":\"" + vacancyId + "\",\"candidate_id\":\"" + candidateId + "\"}").status());
    }
}
