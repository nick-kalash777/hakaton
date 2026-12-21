package ru.hackathon.hiring;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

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

    @Test
    void explainsEveryCriterion() {
        for (String vacancyId : List.of("V1", "V2")) {
            ApiResponse response = get(RECRUITER, "/vacancies/" + vacancyId + "/matches");
            assertEquals(200, response.status());
            JsonNode matches = response.json();
            assertTrue(matches.isArray());
            assertEquals(3, matches.size());
            for (JsonNode match : matches) {
                JsonNode criteria = match.path("criteria");
                assertTrue(criteria.isArray());
                assertEquals(3, criteria.size());
                assertEquals(List.of("specialization", "experience", "salary"), criteria.findValuesAsText("criterion"));
                for (JsonNode criterion : criteria) {
                    JsonNode explanation = criterion.path("explanation");
                    assertTrue(explanation.isTextual() && !explanation.textValue().isBlank(), criterion::toString);
                }
            }
        }

        JsonNode secondV1Criteria = get(RECRUITER, "/vacancies/V1/matches").json().at("/1/criteria");
        assertEquals(List.of("1", "0", "1"), secondV1Criteria.findValuesAsText("score"));
    }

    private List<String> ranking(String vacancyId) {
        List<String> ranking = new ArrayList<>();
        get(RECRUITER, "/vacancies/" + vacancyId + "/matches").json().forEach(match ->
                ranking.add(match.at("/candidate/candidate_id").asText() + ":" + match.get("score")));
        return ranking;
    }
}
