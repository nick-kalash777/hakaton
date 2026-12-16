package ru.hackathon.hiring.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CandidateMatcherTest {

    private final CandidateMatcher matcher = new CandidateMatcher();

    @ParameterizedTest
    @CsvSource({"Java, 1", "' jAVA ', 1", "'\u00a0Java\u202f', 1", "JavaScript, 0", "QA, 0"})
    void comparesSpecializationIgnoringCaseAndWhitespace(String specialization, int score) {
        assertEquals(score, matcher.evaluateSpecialization(vacancy(), candidate("K1", specialization, 3, "1")).score());
    }

    @ParameterizedTest
    @CsvSource({"2, 0", "3, 1", "4, 1"})
    void requiresMinimumExperience(int years, int score) {
        assertEquals(score, matcher.evaluateExperience(vacancy(), candidate("K1", "Java", years, "1")).score());
    }

    @ParameterizedTest
    @CsvSource({"199999.99, 1", "200000.00, 1", "200000.01, 0"})
    void limitsSalaryByBudget(String salary, int score) {
        assertEquals(score, matcher.evaluateSalary(vacancy(), candidate("K1", "Java", 3, salary)).score());
    }

    @Test
    void sortsByScoreDescendingThenNaturalIdAscending() {
        List<Candidate> input = List.of(
                candidate("K10", "Java", 4, "180000"),
                candidate("K2", "Java", 4, "180000"),
                candidate("K3", "QA", 1, "250000"),
                candidate("K1", "Java", 4, "180000"));

        List<String> ids = matcher.match(vacancy(), input).stream()
                .map(m -> m.candidate().candidateId())
                .toList();

        assertEquals(List.of("K1", "K2", "K10", "K3"), ids);
    }

    private Vacancy vacancy() {
        return new Vacancy("V1", "C1", "Java-разработчик", "Java", 3, new BigDecimal("200000"), VacancyStatus.OPEN);
    }

    private Candidate candidate(String id, String specialization, int years, String salary) {
        return new Candidate(id, "Тест", specialization, years, new BigDecimal(salary));
    }
}
