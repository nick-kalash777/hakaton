package ru.hackathon.hiring;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JsonValidationTest extends ApiTestBase {

    @Test
    void validatesOptionalBodiesBeforeEveryTransition() {
        assertEquals(201, post(RECRUITER, "/applications", """
                {"vacancy_id":"V1","candidate_id":"K1"}""").status());

        checkTransition(C1, "/applications/A1/accept", "accepted");
        checkTransition(C1, "/applications/A1/confirm-offer", "offer_confirmed");
        checkTransition(RECRUITER, "/applications/A1/start", "started");
        checkTransition(RECRUITER, "/vacancies/V1/close", "closed");
    }

    private void checkTransition(String actor, String path, String status) {
        for (String invalid : List.of("{", " ", "null", "[]", "true", "{} {}", "{\"x\":1,\"x\":2}")) {
            assertRejectedWithoutChanges(400, actor, "POST", path, invalid);
        }
        ApiResponse result = post(actor, path, "{}");
        assertEquals(200, result.status());
        assertEquals(status, result.text("/status"));
    }

    @Test
    void duplicateVacancyIdDoesNotGrantEitherCompanyAccess() {
        for (String body : List.of(
                """
                {"vacancy_id":"V1","vacancy_id":"V2","candidate_id":"K1"}""",
                """
                {"vacancy_id":"V2","candidate_id":"K1","vacancy_id":"V1"}""",
                """
                {"vacancy_id":"V1","vacancy_\\u0069d":"V2","candidate_id":"K1"}""")) {
            assertRejectedWithoutChanges(400, RECRUITER, "POST", "/applications", body);
        }
        assertEquals(403, get(C1, "/candidates/K1").status());
        assertEquals(403, get(C2, "/candidates/K1").status());
    }

    @Test
    void rejectsDuplicateKeysRegardlessOfPositionOrNesting() {
        for (String body : List.of(
                """
                {"name":"Alice","name":"Bob","specialization":"QA","experience_years":1,"salary_expectation":100}""",
                """
                {"name":"Alice","specialization":"QA","experience_years":1,"salary_expectation":100,"name":"Bob"}""",
                """
                {"name":"Alice","specialization":"QA","experience_years":1,"salary_expectation":100,
                 "extra":{"x":1,"x":1}}""")) {
            assertRejectedWithoutChanges(400, RECRUITER, "POST", "/candidates", body);
        }
    }
}
