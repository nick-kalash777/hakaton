package ru.hackathon.hiring.domain;

import java.util.Map;

public record AnalyticsSummary(Map<VacancyStatus, Integer> vacancies, Map<ApplicationStatus, Integer> applications) {
}
