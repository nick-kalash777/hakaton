package ru.hackathon.hiring.persistence;

import ru.hackathon.hiring.domain.Vacancy;
import ru.hackathon.hiring.domain.VacancyStatus;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class VacancyRepository {

    private static final String COLUMNS = """
            vacancy_id, company_id, title, specialization, min_experience_years, salary_budget_max, status""";

    private final Database db;

    public VacancyRepository(Database db) {
        this.db = db;
    }

    public String nextId() {
        return db.nextId("vacancies", "vacancy_id", "V");
    }

    public void insert(Vacancy vacancy) {
        db.update("""
                INSERT INTO vacancies (vacancy_id, company_id, title, specialization,
                    min_experience_years, salary_budget_max, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                vacancy.vacancyId(),
                vacancy.companyId(),
                vacancy.title(),
                vacancy.specialization(),
                vacancy.minExperienceYears(),
                vacancy.salaryBudgetMax().toPlainString(),
                Database.toDbValue(vacancy.status()));
    }

    public void updateStatus(Vacancy vacancy) {
        db.update("UPDATE vacancies SET status = ? WHERE vacancy_id = ?",
                Database.toDbValue(vacancy.status()), vacancy.vacancyId());
    }

    public Optional<Vacancy> findById(String vacancyId) {
        return db.queryFirst("SELECT " + COLUMNS + " FROM vacancies WHERE vacancy_id = ?",
                VacancyRepository::mapRow, vacancyId);
    }

    public List<Vacancy> findAll(String companyId) {
        return db.query("SELECT " + COLUMNS + """
                 FROM vacancies
                WHERE ?1 IS NULL OR company_id = ?1
                ORDER BY length(vacancy_id), vacancy_id
                """,
                VacancyRepository::mapRow, companyId);
    }

    private static Vacancy mapRow(ResultSet rs) throws SQLException {
        return new Vacancy(
                rs.getString("vacancy_id"),
                rs.getString("company_id"),
                rs.getString("title"),
                rs.getString("specialization"),
                rs.getInt("min_experience_years"),
                new BigDecimal(rs.getString("salary_budget_max")),
                Database.fromDbValue(VacancyStatus.class, rs.getString("status")));
    }
}
