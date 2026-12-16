package ru.hackathon.hiring.domain;

import ru.hackathon.hiring.domain.error.ConflictException;

import java.math.BigDecimal;

public record Vacancy(
        String vacancyId,
        String companyId,
        String title,
        String specialization,
        int minExperienceYears,
        BigDecimal salaryBudgetMax,
        VacancyStatus status) {

    public void requireOpen() {
        if (status != VacancyStatus.OPEN) {
            throw new ConflictException("Вакансия " + vacancyId + " закрыта");
        }
    }

    public Vacancy close() {
        requireOpen();
        return new Vacancy(vacancyId, companyId, title, specialization, minExperienceYears, salaryBudgetMax,
                VacancyStatus.CLOSED);
    }
}
