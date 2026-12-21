package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.Role;
import ru.hackathon.hiring.service.ApplicationService;

import java.util.List;
import java.util.Set;

public final class ApplicationRoutes {

    private final ApplicationService applications;
    private final JsonCodec json;

    public ApplicationRoutes(ApplicationService applications, JsonCodec json) {
        this.applications = applications;
        this.json = json;
    }

    public List<Route> routes() {
        Set<Role> recruiter = Set.of(Role.RECRUITER);
        Set<Role> company = Set.of(Role.COMPANY);
        return List.of(
                new Route("POST", "/applications", recruiter, this::propose),
                new Route("POST", "/applications/{id}/accept", company, this::accept),
                new Route("POST", "/applications/{id}/reject", company, this::reject),
                new Route("POST", "/applications/{id}/confirm-offer", company, this::confirmOffer),
                new Route("POST", "/applications/{id}/start", recruiter, this::start),
                new Route("GET", "/applications/{id}/history", Set.of(Role.values()), this::history),
                new Route("GET", "/applications/{id}/checklist", recruiter, this::checklist),
                new Route("PATCH", "/applications/{id}/checklist/{item_code}", recruiter, this::updateChecklist));
    }

    private Response propose(Request request) {
        var payload = json.read(request, ApplicationService.ProposeRequest.class);
        return json.write(201, applications.propose(request.actor(), payload));
    }

    private Response accept(Request request) {
        json.validateOptionalObject(request);
        return json.write(200, applications.accept(request.actor(), request.path("id")));
    }

    private Response reject(Request request) {
        var payload = json.read(request, ApplicationService.RejectRequest.class);
        return json.write(200, applications.reject(request.actor(), request.path("id"), payload));
    }

    private Response confirmOffer(Request request) {
        json.validateOptionalObject(request);
        return json.write(200, applications.confirmOffer(request.actor(), request.path("id")));
    }

    private Response start(Request request) {
        json.validateOptionalObject(request);
        return json.write(200, applications.start(request.actor(), request.path("id")));
    }

    private Response history(Request request) {
        return json.write(200, applications.history(request.actor(), request.path("id")));
    }

    private Response checklist(Request request) {
        return json.write(200, applications.checklist(request.actor(), request.path("id")));
    }

    private Response updateChecklist(Request request) {
        var payload = json.read(request, ApplicationService.ChecklistUpdateRequest.class);
        return json.write(200, applications.updateChecklistItem(
                request.actor(), request.path("id"), request.path("item_code"), payload));
    }
}
