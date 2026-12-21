package ru.hackathon.hiring;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class MatchingTest extends ApiTestBase {

    @Test
    void ranksCandidatesForJavaVacancy() {
        assertEquals(List.of("K1:3", "K2:2", "K3:0"), ranking("V1"));
    }

    @Test
    void ordersEqualScoresByCandidateId() {
        assertEquals(List.of("K1:1", "K3:1", "K2:0"), ranking("V2"));
    }

    @Test
    void ordersGeneratedIdsNumerically() {
        for (int i = 4; i <= 10; i++) {
            assertEquals(201, post(RECRUITER, "/candidates", """
                    {"name":"Тест","specialization":" java ","experience_years":5,"salary_expectation":1}""").status());
        }

        assertEquals(List.of("K1:3", "K4:3", "K5:3", "K6:3", "K7:3", "K8:3", "K9:3", "K10:3", "K2:2", "K3:0"),
                ranking("V1"));
    }

    @Test
    void matchesSpecializationWithNonBreakingSpaces() {
        ApiResponse created = post(RECRUITER, "/candidates", """
                {"name":"Пётр","specialization":"\\u0085\\u00a0Java\\u00a0\\u0085","experience_years":4,"salary_expectation":150000}""");
        assertEquals(201, created.status());
        assertEquals("Java", created.text("/specialization"));

        ApiResponse matches = get(RECRUITER, "/vacancies/V1/matches");
        assertEquals(200, matches.status());
        for (JsonNode row : matches.json()) {
            if (created.text("/candidate_id").equals(row.at("/candidate/candidate_id").asText())) {
                assertEquals(3, row.path("score").asInt(-1));
                return;
            }
        }
        fail("Созданный кандидат отсутствует в подборе");
    }

    @ParameterizedTest
    @CsvSource({
        "V1, K1, 1, 1, 1",
        "V1, K2, 1, 0, 1",
        "V1, K3, 0, 0, 0",
        "V2, K1, 0, 1, 0",
        "V2, K2, 0, 0, 0",
        "V2, K3, 1, 0, 0"
    })
    void explainsEveryCriterion(String vacancyId, String candidateId, int specialization, int experience, int salary) {
        ApiResponse response = get(RECRUITER, "/vacancies/" + vacancyId + "/matches");
        assertEquals(200, response.status());
        var matches = response.json();
        assertTrue(matches.isArray());
        assertEquals(3, matches.size());
        var match = matches.valueStream()
                .filter(row -> candidateId.equals(row.at("/candidate/candidate_id").asText()))
                .findFirst().orElseThrow();
        var criteria = match.path("criteria");
        assertEquals(3, criteria.size());
        assertEquals(List.of("specialization", "experience", "salary"), criteria.findValuesAsText("criterion"));
        assertEquals(List.of(specialization, experience, salary),
                criteria.valueStream().map(row -> row.path("score").asInt(-1)).toList());

        var vacancy = get(RECRUITER, "/vacancies/" + vacancyId);
        var candidate = get(RECRUITER, "/candidates/" + candidateId);
        String required = vacancy.text("/specialization");
        assertEquals(specialization == 1 ? "Специализация совпадает: " + required
                        : "Специализации различаются: требуется " + required + ", у кандидата " + candidate.text("/specialization"),
                criteria.at("/0/explanation").asText());
        assertEquals((experience == 1 ? "Опыта достаточно" : "Опыта недостаточно")
                        + ": минимум " + vacancy.text("/min_experience_years")
                        + ", у кандидата " + candidate.text("/experience_years"),
                criteria.at("/1/explanation").asText());
        assertEquals((salary == 1 ? "Ожидания в пределах бюджета" : "Ожидания превышают бюджет")
                        + ": бюджет " + vacancy.text("/salary_budget_max")
                        + ", ожидания " + candidate.text("/salary_expectation"),
                criteria.at("/2/explanation").asText());
    }

    private List<String> ranking(String vacancyId) {
        List<String> ranking = new ArrayList<>();
        get(RECRUITER, "/vacancies/" + vacancyId + "/matches").json().forEach(match ->
                ranking.add(match.at("/candidate/candidate_id").asText() + ":" + match.get("score")));
        return ranking;
    }
}
