package ru.hackathon.hiring.service;

import ru.hackathon.hiring.domain.Actor;
import ru.hackathon.hiring.domain.AnalyticsSummary;
import ru.hackathon.hiring.domain.VacancyDemand;
import ru.hackathon.hiring.persistence.AnalyticsRepository;
import ru.hackathon.hiring.persistence.Database;

import java.util.List;

public final class AnalyticsService {

    private final Database db;
    private final AnalyticsRepository analytics;

    public AnalyticsService(Database db, AnalyticsRepository analytics) {
        this.db = db;
        this.analytics = analytics;
    }

    public AnalyticsSummary summary(Actor actor) {
        return db.inReadTransaction(() -> new AnalyticsSummary(
                analytics.countVacancies(actor.companyId()),
                analytics.countApplications(actor.companyId())));
    }

    public List<VacancyDemand> demand(Actor actor) {
        return db.inReadTransaction(() -> analytics.countApplicationsByVacancy(actor.companyId()));
    }
}
