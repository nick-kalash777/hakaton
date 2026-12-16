package ru.hackathon.hiring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreationTest extends ApiTestBase {

    private static final String VACANCY = """
            {"company_id":"C2","status":"closed","title":"Go-разработчик","specialization":"Go",\
            "min_experience_years":0,"salary_budget_max":150000.50}""";
    private static final String CANDIDATE = """
            {"name":" Мария ","specialization":" Go ","experience_years":0,"salary_expectation":120000.00}""";

    @Test
    void createsVacancyForCompanyFromHeaderAndNormalizesAmount() {
        ApiResponse created = post(C1, "/vacancies", VACANCY);

        assertEquals(201, created.status());
        assertEquals("V3", created.text("/vacancy_id"));
        assertEquals("C1", created.text("/company_id"));
        assertEquals("open", created.text("/status"));
        assertEquals("150000.5", created.json().get("salary_budget_max").asText());
        assertEquals(created.json(), get(C1, "/vacancies/V3").json());
        assertEquals(List.of("V3|C1|Go-разработчик|Go|0|150000.5|open"),
                rows("SELECT * FROM vacancies WHERE vacancy_id = 'V3'"));
    }

    @Test
    void createsCandidateAndTrimsWhitespace() {
        ApiResponse created = post(RECRUITER, "/candidates", CANDIDATE);

        assertEquals(201, created.status());
        assertEquals("K4", created.text("/candidate_id"));
        assertEquals("Мария", created.text("/name"));
        assertEquals("Go", created.text("/specialization"));
        assertEquals("120000", created.json().get("salary_expectation").asText());
        assertEquals(created.json(), get(RECRUITER, "/candidates/K4").json());
        assertEquals(List.of("K4|Мария|Go|0|120000"), rows("SELECT * FROM candidates WHERE candidate_id = 'K4'"));
    }

    @Test
    void trimsNonBreakingSpacesAndPreservesSupplementaryUnicode() {
        ApiResponse created = post(RECRUITER, "/candidates", """
                {"name":"\\u00a0Иван 𐐷 Петров\\u202f","specialization":"\\u00a0Java Backend\\u00a0",\
                "experience_years":2,"salary_expectation":150000}""");

        assertEquals(201, created.status());
        assertEquals("Иван 𐐷 Петров", created.text("/name"));
        assertEquals("Java Backend", created.text("/specialization"));
        assertEquals(created.json(), get(RECRUITER, "/candidates/K4").json());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "null",
        "[]",
        "{",
        "{}",
        "{\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":\" \",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":\"\\u202f\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":\"\\u0000Z\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":\"\\ud800\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":7,\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":\"A\",\"specialization\":\"\",\"min_experience_years\":1,\"salary_budget_max\":1}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"salary_budget_max\":1}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":-1,\"salary_budget_max\":1}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1.5,\"salary_budget_max\":1}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":\"1\",\"salary_budget_max\":1}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":0}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":\"100000\"}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":10000000000000}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":0.0000001}",
        "{\"title\":\"A\",\"specialization\":\"Go\",\"min_experience_years\":1,\"salary_budget_max\":1} {}"
    })
    void rejectsInvalidVacancy(String body) {
        assertRejectedWithoutChanges(400, C1, "POST", "/vacancies", body);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"specialization\":\"Go\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"\",\"specialization\":\"Go\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"\\u00a0\",\"specialization\":\"Go\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"\\u0000\",\"specialization\":\"QA\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"\\ud800\",\"specialization\":\"QA\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"\\udc00\",\"specialization\":\"QA\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"A\",\"experience_years\":1,\"salary_expectation\":1}",
        "{\"name\":\"A\",\"specialization\":\"Go\",\"salary_expectation\":1}",
        "{\"name\":\"A\",\"specialization\":\"Go\",\"experience_years\":-1,\"salary_expectation\":1}",
        "{\"name\":\"A\",\"specialization\":\"Go\",\"experience_years\":2.5,\"salary_expectation\":1}",
        "{\"name\":\"A\",\"specialization\":\"Go\",\"experience_years\":1}",
        "{\"name\":\"A\",\"specialization\":\"Go\",\"experience_years\":1,\"salary_expectation\":-5}",
        "{\"name\":\"A\",\"specialization\":\"Go\",\"experience_years\":1,\"salary_expectation\":10000000000000}"
    })
    void rejectsInvalidCandidate(String body) {
        assertRejectedWithoutChanges(400, RECRUITER, "POST", "/candidates", body);
    }
}
