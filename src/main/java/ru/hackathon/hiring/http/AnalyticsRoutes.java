package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.Role;
import ru.hackathon.hiring.service.AnalyticsService;

import java.util.List;
import java.util.Set;

public final class AnalyticsRoutes {

    private final AnalyticsService analytics;
    private final JsonCodec json;

    public AnalyticsRoutes(AnalyticsService analytics, JsonCodec json) {
        this.analytics = analytics;
        this.json = json;
    }

    public List<Route> routes() {
        Set<Role> all = Set.of(Role.values());
        return List.of(
                new Route("GET", "/analytics/summary", all, this::summary),
                new Route("GET", "/analytics/vacancies", all, this::demand));
    }

    private Response summary(Request request) {
        return json.write(200, analytics.summary(request.actor()));
    }

    private Response demand(Request request) {
        return json.write(200, analytics.demand(request.actor()));
    }
}
