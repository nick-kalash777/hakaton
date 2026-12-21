package ru.hackathon.hiring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessTest extends ApiTestBase {

    @BeforeEach
    void proposeCandidate() {
        assertEquals(201, post(RECRUITER, "/applications", "{\"vacancy_id\":\"V1\",\"candidate_id\":\"K1\"}").status());
    }

    @Test
    void normalizesUnreservedPathEscapesWithoutChangingAccessOrSegmentBoundaries() {
        assertEquals(get(C1, "/vacancies/V1").json(), get(C1, "/%76acancies/%56%31").json());
        assertEquals(200, get(RECRUITER, "/vacancies/%561").status());
        assertEquals(200, get(C1, "/candidates/%4b1").status());
        assertRejectedWithoutChanges(403, C2, "GET", "/vacancies/%561", "");
        assertRejectedWithoutChanges(403, C2, "POST", "/applications/%411/accept", "");
        assertRejectedWithoutChanges(404, C1, "POST", "/applications/A1%2Faccept", "");
        assertRejectedWithoutChanges(404, C1, "GET", "/vacancies/%25561", "");
        assertEquals("accepted", post(C1, "/applications/%411/accept").text("/status"));
    }

    @Test
    void rejectsAmbiguousIdentityBeforeWriting() {
        String vacancy = """
                {"title":"QA","specialization":"QA","min_experience_years":0,"salary_budget_max":1}""";
        assertRejectedWithoutChanges(400, C1, "POST", "/vacancies", vacancy, "X-Company-Id", "C2");
        assertRejectedWithoutChanges(400, C2, "POST", "/vacancies", vacancy, "x-company-id", "C1");
        assertRejectedWithoutChanges(400, C1, "POST", "/vacancies", vacancy, "X-Company-Id", "C1");
        assertRejectedWithoutChanges(400, "company:C1, C2", "POST", "/vacancies", vacancy);
        assertRejectedWithoutChanges(400, C1, "POST", "/vacancies", vacancy, "X-Role", "recruiter");
        assertRejectedWithoutChanges(400, RECRUITER, "POST", "/vacancies", vacancy, "X-Role", "company");
    }

    @Test
    void listsOnlyVisibleVacancies() {
        assertEquals(List.of("V1", "V2"), vacancyIds(RECRUITER));
        assertEquals(List.of("V1"), vacancyIds(C1));
        assertEquals(List.of("V2"), vacancyIds(C2));
    }

    @Test
    void showsProposedCandidateEvenAfterRejection() {
        ApiResponse decision = post(C1, "/applications/A1/reject", "{\"reason\":\"Не подходит\"}");
        assertEquals(200, decision.status());
        assertEquals("rejected", decision.text("/status"));

        ApiResponse card = get(C1, "/candidates/K1");
        assertEquals(200, card.status());
        assertEquals("Иван", card.text("/name"));
    }

    @Test
    void returns405ForUnsupportedMethodOnExistingPath() {
        var before = databaseSnapshot();
        ApiResponse response = send(RECRUITER, "DELETE", "/vacancies", "");

        assertEquals(405, response.status());
        assertFalse(response.json().at("/error/message").asText().isBlank());
        assertTrue(response.header("Allow").contains("GET"));
        assertTrue(response.header("Allow").contains("POST"));
        assertEquals(before, databaseSnapshot());
    }

    @ParameterizedTest
    @CsvSource({
        "'', GET, /vacancies, 400",
        "admin, GET, /vacancies, 400",
        "company, GET, /vacancies, 400",
        "company:C9, GET, /vacancies, 403",
        "recruiter, GET, /vacancies/V99, 404",
        "recruiter, GET, /candidates/K99, 404",
        "recruiter, GET, /applications/A99/history, 404",
        "recruiter, GET, /unknown, 404",
        "recruiter, GET, /vacancies/, 404",
        "recruiter, GET, /vacancies//matches, 404"
    })
    void rejectsInvalidIdentityAndUnknownObjects(String actor, String method, String path, int status) {
        assertRejectedWithoutChanges(status, actor, method, path, "");
    }

    @ParameterizedTest
    @CsvSource({
        "recruiter, POST, /vacancies",
        "recruiter, POST, /applications/A1/accept",
        "recruiter, POST, /applications/A1/reject",
        "recruiter, POST, /applications/A1/confirm-offer",
        "company:C1, POST, /candidates",
        "company:C1, POST, /applications",
        "company:C1, GET, /vacancies/V1/matches",
        "company:C1, POST, /vacancies/V1/close",
        "company:C1, POST, /applications/A1/start",
        "company:C1, GET, /applications/A1/checklist",
        "company:C1, PATCH, /applications/A1/checklist/visa"
    })
    void rejectsOperationsOfAnotherRole(String actor, String method, String path) {
        assertRejectedWithoutChanges(403, actor, method, path, "");
    }

    @ParameterizedTest
    @CsvSource({
        "company:C2, GET, /vacancies/V1",
        "company:C2, GET, /vacancies/V1/applications",
        "company:C2, GET, /applications/A1/history",
        "company:C2, GET, /candidates/K1",
        "company:C1, GET, /candidates/K2",
        "company:C2, POST, /applications/A1/accept",
        "company:C2, POST, /applications/A1/reject",
        "company:C2, POST, /applications/A1/confirm-offer"
    })
    void rejectsForeignCompany(String actor, String method, String path) {
        assertRejectedWithoutChanges(403, actor, method, path, "{}");
    }

    private List<String> vacancyIds(String actor) {
        return get(actor, "/vacancies").json().findValuesAsText("vacancy_id");
    }
}
