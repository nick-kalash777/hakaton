package ru.hackathon.hiring.persistence;

import ru.hackathon.hiring.domain.Candidate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class CandidateRepository {

    private static final String COLUMNS = "candidate_id, name, specialization, experience_years, salary_expectation";

    private final Database db;

    public CandidateRepository(Database db) {
        this.db = db;
    }

    public String nextId() {
        return db.nextId("candidates", "candidate_id", "K");
    }

    public void insert(Candidate candidate) {
        db.update("""
                INSERT INTO candidates (candidate_id, name, specialization, experience_years, salary_expectation)
                VALUES (?, ?, ?, ?, ?)
                """,
                candidate.candidateId(),
                candidate.name(),
                candidate.specialization(),
                candidate.experienceYears(),
                candidate.salaryExpectation().toPlainString());
    }

    public Optional<Candidate> findById(String candidateId) {
        return db.queryFirst("SELECT " + COLUMNS + " FROM candidates WHERE candidate_id = ?",
                CandidateRepository::mapRow, candidateId);
    }

    public List<Candidate> findAll() {
        return db.query("SELECT " + COLUMNS + " FROM candidates", CandidateRepository::mapRow);
    }

    public boolean isProposedToCompany(String candidateId, String companyId) {
        return db.exists("""
                SELECT 1 FROM applications a
                JOIN vacancies v ON v.vacancy_id = a.vacancy_id
                WHERE a.candidate_id = ? AND v.company_id = ?
                """, candidateId, companyId);
    }

    static Candidate mapRow(ResultSet rs) throws SQLException {
        return new Candidate(
                rs.getString("candidate_id"),
                rs.getString("name"),
                rs.getString("specialization"),
                rs.getInt("experience_years"),
                new BigDecimal(rs.getString("salary_expectation")));
    }
}
