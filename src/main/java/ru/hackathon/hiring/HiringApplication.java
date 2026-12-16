package ru.hackathon.hiring;

import ru.hackathon.hiring.http.ActorResolver;
import ru.hackathon.hiring.http.AnalyticsRoutes;
import ru.hackathon.hiring.http.ApiServer;
import ru.hackathon.hiring.http.ApplicationRoutes;
import ru.hackathon.hiring.http.CandidateRoutes;
import ru.hackathon.hiring.http.CsvCodec;
import ru.hackathon.hiring.http.JsonCodec;
import ru.hackathon.hiring.http.VacancyRoutes;
import ru.hackathon.hiring.persistence.AnalyticsRepository;
import ru.hackathon.hiring.persistence.ApplicationRepository;
import ru.hackathon.hiring.persistence.CandidateRepository;
import ru.hackathon.hiring.persistence.CompanyRepository;
import ru.hackathon.hiring.persistence.Database;
import ru.hackathon.hiring.persistence.VacancyRepository;
import ru.hackathon.hiring.service.AnalyticsService;
import ru.hackathon.hiring.service.ApplicationService;
import ru.hackathon.hiring.service.CandidateService;
import ru.hackathon.hiring.service.CompanyService;
import ru.hackathon.hiring.service.VacancyService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

public final class HiringApplication {

    private HiringApplication() {
    }

    public static ApiServer start(Path databaseFile, int port) throws IOException {
        Path parent = databaseFile.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Database db = new Database(databaseFile);
        db.initialize();

        VacancyRepository vacancyRepo = new VacancyRepository(db);
        CandidateRepository candidateRepo = new CandidateRepository(db);
        ApplicationRepository applicationRepo = new ApplicationRepository(db);
        AnalyticsRepository analyticsRepo = new AnalyticsRepository(db);
        CompanyRepository companyRepo = new CompanyRepository(db);

        CompanyService companyService = new CompanyService(db, companyRepo);
        VacancyService vacancyService = new VacancyService(db, vacancyRepo, candidateRepo, applicationRepo);
        CandidateService candidateService = new CandidateService(db, candidateRepo);
        ApplicationService applicationService = new ApplicationService(db, applicationRepo, candidateRepo, vacancyService);
        AnalyticsService analyticsService = new AnalyticsService(db, analyticsRepo);

        JsonCodec json = new JsonCodec();
        var routes = new ArrayList<>(new VacancyRoutes(vacancyService, applicationService, json, new CsvCodec()).routes());
        routes.addAll(new CandidateRoutes(candidateService, json).routes());
        routes.addAll(new ApplicationRoutes(applicationService, json).routes());
        routes.addAll(new AnalyticsRoutes(analyticsService, json).routes());

        ApiServer server = new ApiServer(port, routes, new ActorResolver(companyService), json);
        server.start();
        return server;
    }
}
