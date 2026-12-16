package ru.hackathon.hiring.domain;

import java.util.Comparator;
import java.util.List;

public final class CandidateMatcher {

    private static final Comparator<CandidateMatch> BY_SCORE_AND_ID = Comparator
            .comparingInt(CandidateMatch::score).reversed()
            .thenComparing(match -> match.candidate().candidateId(), CandidateMatcher::compareIdsNaturally);

    public List<CandidateMatch> match(Vacancy vacancy, List<Candidate> candidates) {
        return candidates.stream()
                .map(candidate -> evaluate(vacancy, candidate))
                .sorted(BY_SCORE_AND_ID)
                .toList();
    }

    public CandidateMatch evaluate(Vacancy vacancy, Candidate candidate) {
        List<CriterionResult> criteria = List.of(
                evaluateSpecialization(vacancy, candidate),
                evaluateExperience(vacancy, candidate),
                evaluateSalary(vacancy, candidate));
        int totalScore = criteria.stream().mapToInt(CriterionResult::score).sum();
        return new CandidateMatch(candidate, totalScore, criteria);
    }

    CriterionResult evaluateSpecialization(Vacancy vacancy, Candidate candidate) {
        String required = TextNormalizer.strip(vacancy.specialization());
        String actual = TextNormalizer.strip(candidate.specialization());
        if (required.equalsIgnoreCase(actual)) {
            return new CriterionResult("specialization", 1, "Специализация совпадает: " + required);
        }
        return new CriterionResult("specialization", 0,
                "Специализации различаются: требуется " + required + ", у кандидата " + actual);
    }

    CriterionResult evaluateExperience(Vacancy vacancy, Candidate candidate) {
        String values = "минимум " + vacancy.minExperienceYears() + ", у кандидата " + candidate.experienceYears();
        if (candidate.experienceYears() >= vacancy.minExperienceYears()) {
            return new CriterionResult("experience", 1, "Опыта достаточно: " + values);
        }
        return new CriterionResult("experience", 0, "Опыта недостаточно: " + values);
    }

    CriterionResult evaluateSalary(Vacancy vacancy, Candidate candidate) {
        String values = "бюджет " + vacancy.salaryBudgetMax().toPlainString()
                + ", ожидания " + candidate.salaryExpectation().toPlainString();
        if (candidate.salaryExpectation().compareTo(vacancy.salaryBudgetMax()) <= 0) {
            return new CriterionResult("salary", 1, "Ожидания в пределах бюджета: " + values);
        }
        return new CriterionResult("salary", 0, "Ожидания превышают бюджет: " + values);
    }

    static int compareIdsNaturally(String a, String b) {
        int lenDiff = Integer.compare(a.length(), b.length());
        return lenDiff != 0 ? lenDiff : a.compareTo(b);
    }

    public record CandidateMatch(Candidate candidate, int score, List<CriterionResult> criteria) {
    }

    public record CriterionResult(String criterion, int score, String explanation) {
    }
}
