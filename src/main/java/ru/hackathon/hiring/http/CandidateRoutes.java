package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.Role;
import ru.hackathon.hiring.service.CandidateService;

import java.util.List;
import java.util.Set;

public final class CandidateRoutes {

    private final CandidateService candidates;
    private final JsonCodec json;

    public CandidateRoutes(CandidateService candidates, JsonCodec json) {
        this.candidates = candidates;
        this.json = json;
    }

    public List<Route> routes() {
        return List.of(
                new Route("POST", "/candidates", Set.of(Role.RECRUITER), this::create),
                new Route("GET", "/candidates/{id}", Set.of(Role.values()), this::get));
    }

    private Response create(Request request) {
        var payload = json.read(request, CandidateService.CreateRequest.class);
        return json.write(201, candidates.create(payload));
    }

    private Response get(Request request) {
        return json.write(200, candidates.get(request.actor(), request.path("id")));
    }
}
