package ru.hackathon.hiring.service;

import ru.hackathon.hiring.domain.Actor;
import ru.hackathon.hiring.domain.CandidateMatcher;
import ru.hackathon.hiring.domain.Vacancy;
import ru.hackathon.hiring.domain.VacancyStatus;
import ru.hackathon.hiring.domain.error.ConflictException;
import ru.hackathon.hiring.domain.error.ForbiddenException;
import ru.hackathon.hiring.domain.error.NotFoundException;
import ru.hackathon.hiring.persistence.ApplicationRepository;
import ru.hackathon.hiring.persistence.CandidateRepository;
import ru.hackathon.hiring.persistence.Database;
import ru.hackathon.hiring.persistence.VacancyRepository;

import java.math.BigDecimal;
import java.util.List;

public final class VacancyService {

    private final Database db;
    private final VacancyRepository vacancies;
    private final CandidateRepository candidates;
    private final ApplicationRepository applications;
    private final CandidateMatcher matcher = new CandidateMatcher();

    public VacancyService(Database db, VacancyRepository vacancies, CandidateRepository candidates,
            ApplicationRepository applications) {
        this.db = db;
        this.vacancies = vacancies;
        this.candidates = candidates;
        this.applications = applications;
    }

    public Vacancy create(Actor actor, CreateRequest request) {
        String title = Validation.requireText("title", request.title());
        String specialization = Validation.requireText("specialization", request.specialization());
        int minExperience = Validation.requireNonNegative("min_experience_years", request.minExperienceYears());
        BigDecimal budget = Validation.requirePositiveAmount("salary_budget_max", request.salaryBudgetMax());
        return db.inWriteTransaction(() -> {
            Vacancy vacancy = new Vacancy(vacancies.nextId(), actor.companyId(), title, specialization,
                    minExperience, budget, VacancyStatus.OPEN);
            vacancies.insert(vacancy);
            return vacancy;
        });
    }

    public List<Vacancy> list(Actor actor) {
        return db.inReadTransaction(() -> vacancies.findAll(actor.companyId()));
    }

    public Vacancy get(Actor actor, String vacancyId) {
        return db.inReadTransaction(() -> requireVisible(actor, vacancyId));
    }

    public List<CandidateMatcher.CandidateMatch> match(Actor actor, String vacancyId) {
        return db.inReadTransaction(() -> {
            Vacancy vacancy = requireVisible(actor, vacancyId);
            vacancy.requireOpen();
            return matcher.match(vacancy, candidates.findAll());
        });
    }

    public Vacancy close(Actor actor, String vacancyId) {
        return db.inWriteTransaction(() -> {
            Vacancy closed = requireVisible(actor, vacancyId).close();
            if (!applications.hasStarted(vacancyId)) {
                throw new ConflictException("Вакансию можно закрыть только после выхода кандидата на работу");
            }
            vacancies.updateStatus(closed);
            return closed;
        });
    }

    Vacancy requireVisible(Actor actor, String vacancyId) {
        Vacancy vacancy = vacancies.findById(vacancyId)
                .orElseThrow(() -> new NotFoundException("Вакансия " + vacancyId + " не найдена"));
        if (!actor.canAccessCompany(vacancy.companyId())) {
            throw new ForbiddenException("Вакансия принадлежит другой компании");
        }
        return vacancy;
    }

    public record CreateRequest(
            String title,
            String specialization,
            Integer minExperienceYears,
            BigDecimal salaryBudgetMax) {
    }
}
