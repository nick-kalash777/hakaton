package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.ProposedCandidate;
import ru.hackathon.hiring.domain.Role;
import ru.hackathon.hiring.service.ApplicationService;
import ru.hackathon.hiring.service.VacancyService;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class VacancyRoutes {

    private final VacancyService vacancies;
    private final ApplicationService applications;
    private final JsonCodec json;
    private final CsvCodec csv;

    public VacancyRoutes(VacancyService vacancies, ApplicationService applications, JsonCodec json, CsvCodec csv) {
        this.vacancies = vacancies;
        this.applications = applications;
        this.json = json;
        this.csv = csv;
    }

    public List<Route> routes() {
        Set<Role> all = Set.of(Role.values());
        return List.of(
                new Route("POST", "/vacancies", Set.of(Role.COMPANY), this::create),
                new Route("GET", "/vacancies", all, this::list),
                new Route("GET", "/vacancies/{id}", all, this::get),
                new Route("GET", "/vacancies/{id}/matches", Set.of(Role.RECRUITER), this::matches),
                new Route("GET", "/vacancies/{id}/applications", all, this::applications),
                new Route("GET", "/vacancies/{id}/applications/csv", all, this::exportApplications),
                new Route("POST", "/vacancies/{id}/close", Set.of(Role.RECRUITER), this::close));
    }

    private Response create(Request request) {
        var payload = json.read(request, VacancyService.CreateRequest.class);
        return json.write(201, vacancies.create(request.actor(), payload));
    }

    private Response list(Request request) {
        return json.write(200, vacancies.list(request.actor()));
    }

    private Response get(Request request) {
        return json.write(200, vacancies.get(request.actor(), request.path("id")));
    }

    private Response matches(Request request) {
        return json.write(200, vacancies.match(request.actor(), request.path("id")));
    }

    private Response applications(Request request) {
        return json.write(200, applications.listByVacancy(request.actor(), request.path("id")));
    }

    private Response exportApplications(Request request) {
        String vacancyId = request.path("id");
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("application_id", "candidate_id", "candidate_name", "status"));
        for (ProposedCandidate item : applications.listByVacancy(request.actor(), vacancyId)) {
            rows.add(List.of(
                    item.applicationId(),
                    item.candidate().candidateId(),
                    item.candidate().name(),
                    item.status().code()));
        }
        return csv.write("applications-" + vacancyId + ".csv", rows);
    }

    private Response close(Request request) {
        json.validateOptionalObject(request);
        return json.write(200, vacancies.close(request.actor(), request.path("id")));
    }
}
