package ru.hackathon.hiring.persistence;

import ru.hackathon.hiring.domain.ApplicationStatus;
import ru.hackathon.hiring.domain.VacancyDemand;
import ru.hackathon.hiring.domain.VacancyStatus;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class AnalyticsRepository {

    private final Database db;

    public AnalyticsRepository(Database db) {
        this.db = db;
    }

    public Map<VacancyStatus, Integer> countVacancies(String companyId) {
        return countByStatus(VacancyStatus.class, """
                SELECT status, COUNT(*) AS total FROM vacancies
                WHERE ?1 IS NULL OR company_id = ?1
                GROUP BY status
                """, companyId);
    }

    public Map<ApplicationStatus, Integer> countApplications(String companyId) {
        return countByStatus(ApplicationStatus.class, """
                SELECT a.status, COUNT(*) AS total FROM applications a
                JOIN vacancies v ON v.vacancy_id = a.vacancy_id
                WHERE ?1 IS NULL OR v.company_id = ?1
                GROUP BY a.status
                """, companyId);
    }

    public List<VacancyDemand> countApplicationsByVacancy(String companyId) {
        return db.query("""
                SELECT v.vacancy_id, v.title, COUNT(a.application_id) AS total
                FROM vacancies v
                LEFT JOIN applications a ON a.vacancy_id = v.vacancy_id
                WHERE ?1 IS NULL OR v.company_id = ?1
                GROUP BY v.vacancy_id, v.title
                ORDER BY length(v.vacancy_id), v.vacancy_id
                """,
                rs -> new VacancyDemand(rs.getString("vacancy_id"), rs.getString("title"), rs.getInt("total")),
                companyId);
    }

    private <E extends Enum<E>> Map<E, Integer> countByStatus(Class<E> type, String sql, String companyId) {
        Map<E, Integer> counts = new EnumMap<>(type);
        for (E status : type.getEnumConstants()) {
            counts.put(status, 0);
        }
        db.query(sql,
                rs -> Map.entry(Database.fromDbValue(type, rs.getString("status")), rs.getInt("total")),
                companyId)
                .forEach(row -> counts.put(row.getKey(), row.getValue()));
        return counts;
    }
}
