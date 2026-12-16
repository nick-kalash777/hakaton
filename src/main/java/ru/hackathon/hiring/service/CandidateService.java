package ru.hackathon.hiring.service;

import ru.hackathon.hiring.domain.Actor;
import ru.hackathon.hiring.domain.Candidate;
import ru.hackathon.hiring.domain.error.ForbiddenException;
import ru.hackathon.hiring.domain.error.NotFoundException;
import ru.hackathon.hiring.persistence.CandidateRepository;
import ru.hackathon.hiring.persistence.Database;

import java.math.BigDecimal;

public final class CandidateService {

    private final Database db;
    private final CandidateRepository candidates;

    public CandidateService(Database db, CandidateRepository candidates) {
        this.db = db;
        this.candidates = candidates;
    }

    public Candidate create(CreateRequest request) {
        String name = Validation.requireText("name", request.name());
        String specialization = Validation.requireText("specialization", request.specialization());
        int experience = Validation.requireNonNegative("experience_years", request.experienceYears());
        BigDecimal salary = Validation.requirePositiveAmount("salary_expectation", request.salaryExpectation());
        return db.inWriteTransaction(() -> {
            Candidate candidate = new Candidate(candidates.nextId(), name, specialization, experience, salary);
            candidates.insert(candidate);
            return candidate;
        });
    }

    public Candidate get(Actor actor, String candidateId) {
        return db.inReadTransaction(() -> {
            Candidate candidate = candidates.findById(candidateId)
                    .orElseThrow(() -> new NotFoundException("Кандидат " + candidateId + " не найден"));
            if (actor.isCompany() && !candidates.isProposedToCompany(candidateId, actor.companyId())) {
                throw new ForbiddenException("Кандидат не был предложен вашей компании");
            }
            return candidate;
        });
    }

    public record CreateRequest(
            String name,
            String specialization,
            Integer experienceYears,
            BigDecimal salaryExpectation) {
    }
}
