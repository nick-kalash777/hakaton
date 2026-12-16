package ru.hackathon.hiring.domain;

import java.math.BigDecimal;

public record Candidate(
        String candidateId,
        String name,
        String specialization,
        int experienceYears,
        BigDecimal salaryExpectation) {
}
