package ru.hackathon.hiring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HiringProcessTest extends ApiTestBase {

    private static final List<String> NEW_CHECKLIST = List.of(
            "work_permit|разрешение на работу|0",
            "visa|виза|0",
            "housing|жильё|0",
            "settlement|первичное обустройство|0");

    @Test
    void proposesCandidate() {
        ApiResponse proposed = propose("V1", "K1");

        assertEquals(201, proposed.status());
        assertEquals("proposed", proposed.text("/status"));
        ApiResponse visible = get(C1, "/vacancies/V1/applications");
        assertEquals("A1", visible.text("/0/application_id"));
        assertEquals("proposed", visible.text("/0/status"));
        assertEquals("Иван", visible.text("/0/candidate/name"));
        assertEquals(List.of("null|proposed|recruiter|null"), history("A1"));
    }

    @Test
    void allowsSameCandidateForAnotherVacancyOnly() {
        propose("V1", "K1");

        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/applications", proposal("V1", "K1"));
        assertEquals(201, propose("V2", "K1").status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"vacancy_id\":\"V1\"}", "{\"candidate_id\":\"K1\"}"})
    void requiresVacancyAndCandidate(String body) {
        assertRejectedWithoutChanges(400, RECRUITER, "POST", "/applications", body);
    }

    @Test
    void rejectsProposalOfUnknownObjects() {
        assertRejectedWithoutChanges(404, RECRUITER, "POST", "/applications", proposal("V99", "K1"));
        assertRejectedWithoutChanges(404, RECRUITER, "POST", "/applications", proposal("V1", "K99"));
    }

    @Test
    void storesRejectionReason() {
        propose("V1", "K1");

        ApiResponse rejected = post(C1, "/applications/A1/reject", "{\"reason\":\"Нет опыта в домене\"}");

        assertEquals(200, rejected.status());
        assertEquals("rejected", rejected.text("/status"));
        ApiResponse history = get(C1, "/applications/A1/history");
        assertEquals("proposed", history.text("/1/from_status"));
        assertEquals("rejected", history.text("/1/to_status"));
        assertEquals("company", history.text("/1/actor_role"));
        assertEquals("Нет опыта в домене", history.text("/1/reason"));
        assertEquals(rows("SELECT changed_at FROM application_history WHERE id = 2"),
                List.of(history.text("/1/changed_at")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "{}",
        "{\"reason\":\"\"}",
        "{\"reason\":\"  \"}",
        "{\"reason\":\"\\u00a0\"}",
        "{\"reason\":\"\\u0085\"}",
        "{\"reason\":\"\\u202f\"}",
        "{\"reason\":\"\\u0000\"}",
        "{\"reason\":\"\\ud800\"}",
        "{\"reason\":5}"
    })
    void requiresRejectionReason(String body) {
        assertEquals(201, propose("V1", "K1").status());

        assertRejectedWithoutChanges(400, C1, "POST", "/applications/A1/reject", body);
    }

    @Test
    void forbidsSkippingStatuses() {
        propose("V1", "K1");

        assertRejectedWithoutChanges(409, C1, "POST", "/applications/A1/confirm-offer", "");
        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/applications/A1/start", "");
        assertRejectedWithoutChanges(409, RECRUITER, "PATCH", "/applications/A1/checklist/visa", "{\"completed\":true}");
    }

    @Test
    void confirmsOfferWithChecklistOnce() {
        propose("V1", "K1");
        assertEquals("accepted", post(C1, "/applications/A1/accept").text("/status"));
        assertEquals(0, get(RECRUITER, "/applications/A1/checklist").json().size());

        assertEquals("offer_confirmed", post(C1, "/applications/A1/confirm-offer").text("/status"));

        assertEquals(NEW_CHECKLIST, checklist("A1"));
        assertEquals(List.of("null|proposed|recruiter|null", "proposed|accepted|company|null",
                "accepted|offer_confirmed|company|null"), history("A1"));
        assertRejectedWithoutChanges(409, C1, "POST", "/applications/A1/confirm-offer", "");
    }

    @Test
    void rollsBackOfferWhenChecklistCannotBeCreated() {
        assertEquals(201, propose("V1", "K1").status());
        assertEquals(200, post(C1, "/applications/A1/accept").status());
        execute("INSERT INTO relocation_items VALUES ('A1', 'settlement', 'первичное обустройство', 0, 3)");

        assertRejectedWithoutChanges(500, C1, "POST", "/applications/A1/confirm-offer", "");
    }

    @Test
    void marksChecklistItemsIdempotently() {
        confirmOffer("V1", "K1", "A1");

        for (int i = 0; i < 2; i++) {
            ApiResponse marked = patch(RECRUITER, "/applications/A1/checklist/visa", "{\"completed\":true}");
            assertEquals(200, marked.status());
            assertTrue(marked.json().get("completed").asBoolean());
        }

        assertEquals(List.of(
                "work_permit|разрешение на работу|0",
                "visa|виза|1",
                "housing|жильё|0",
                "settlement|первичное обустройство|0"), checklist("A1"));
        assertRejectedWithoutChanges(400, RECRUITER, "PATCH", "/applications/A1/checklist/visa", "{}");
        assertRejectedWithoutChanges(400, RECRUITER, "PATCH", "/applications/A1/checklist/visa",
                "{\"completed\":\"true\"}");
        assertRejectedWithoutChanges(404, RECRUITER, "PATCH", "/applications/A1/checklist/car",
                "{\"completed\":true}");
    }

    @Test
    void closesVacancyAndFreezesApplications() {
        confirmOffer("V1", "K1", "A1");
        propose("V1", "K2");
        propose("V1", "K3");
        post(C1, "/applications/A3/accept");
        assertEquals("started", post(RECRUITER, "/applications/A1/start").text("/status"));

        assertEquals("offer_confirmed|started|recruiter|null", history("A1").get(3));
        assertEquals("closed", post(RECRUITER, "/vacancies/V1/close").text("/status"));

        assertEquals(List.of("A1|started", "A2|proposed", "A3|accepted"),
                rows("SELECT application_id, status FROM applications ORDER BY application_id"));
        post(RECRUITER, "/candidates", """
                {"name":"Мария","specialization":"Java","experience_years":5,"salary_expectation":100000}""");
        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/applications", proposal("V1", "K4"));
        assertRejectedWithoutChanges(409, C1, "POST", "/applications/A2/accept", "");
        assertRejectedWithoutChanges(409, C1, "POST", "/applications/A2/reject", "{\"reason\":\"Нет\"}");
        assertRejectedWithoutChanges(409, C1, "POST", "/applications/A3/confirm-offer", "");
        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/vacancies/V1/close", "");
        assertRejectedWithoutChanges(409, RECRUITER, "GET", "/vacancies/V1/matches", "");
        assertEquals(200, patch(RECRUITER, "/applications/A1/checklist/housing", "{\"completed\":true}").status());
        assertEquals("1", rows("SELECT completed FROM relocation_items WHERE item_code = 'housing'").get(0));
    }

    @Test
    void forbidsStartAfterVacancyClosed() {
        confirmOffer("V1", "K1", "A1");
        confirmOffer("V1", "K2", "A2");
        assertEquals(200, post(RECRUITER, "/applications/A1/start").status());
        assertEquals(200, post(RECRUITER, "/vacancies/V1/close").status());

        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/applications/A2/start", "");
    }

    @Test
    void forbidsClosingWithoutStartedCandidate() {
        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/vacancies/V1/close", "");
        confirmOffer("V1", "K1", "A1");
        assertRejectedWithoutChanges(409, RECRUITER, "POST", "/vacancies/V1/close", "");
    }

    private void confirmOffer(String vacancyId, String candidateId, String applicationId) {
        assertEquals(201, propose(vacancyId, candidateId).status());
        assertEquals(200, post(C1, "/applications/" + applicationId + "/accept").status());
        assertEquals(200, post(C1, "/applications/" + applicationId + "/confirm-offer").status());
    }

    private ApiResponse propose(String vacancyId, String candidateId) {
        return post(RECRUITER, "/applications", proposal(vacancyId, candidateId));
    }

    private String proposal(String vacancyId, String candidateId) {
        return "{\"vacancy_id\":\"" + vacancyId + "\",\"candidate_id\":\"" + candidateId + "\"}";
    }

    private List<String> history(String applicationId) {
        return rows("SELECT from_status, to_status, actor_role, reason FROM application_history "
                + "WHERE application_id = '" + applicationId + "' ORDER BY id");
    }

    private List<String> checklist(String applicationId) {
        return rows("SELECT item_code, item_name, completed FROM relocation_items "
                + "WHERE application_id = '" + applicationId + "' ORDER BY sort_order");
    }
}
