package ru.hackathon.hiring.persistence;

import ru.hackathon.hiring.domain.ApplicationStatus;
import ru.hackathon.hiring.domain.ChecklistItem;
import ru.hackathon.hiring.domain.HistoryEntry;
import ru.hackathon.hiring.domain.JobApplication;
import ru.hackathon.hiring.domain.ProposedCandidate;
import ru.hackathon.hiring.domain.Role;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class ApplicationRepository {

    private final Database db;

    public ApplicationRepository(Database db) {
        this.db = db;
    }

    public String nextId() {
        return db.nextId("applications", "application_id", "A");
    }

    public void insert(JobApplication application) {
        db.update("INSERT INTO applications (application_id, vacancy_id, candidate_id, status) VALUES (?, ?, ?, ?)",
                application.applicationId(),
                application.vacancyId(),
                application.candidateId(),
                Database.toDbValue(application.status()));
    }

    public void updateStatus(JobApplication application) {
        db.update("UPDATE applications SET status = ? WHERE application_id = ?",
                Database.toDbValue(application.status()), application.applicationId());
    }

    public Optional<JobApplication> findById(String applicationId) {
        return db.queryFirst(
                "SELECT application_id, vacancy_id, candidate_id, status FROM applications WHERE application_id = ?",
                rs -> new JobApplication(
                        rs.getString("application_id"),
                        rs.getString("vacancy_id"),
                        rs.getString("candidate_id"),
                        Database.fromDbValue(ApplicationStatus.class, rs.getString("status"))),
                applicationId);
    }

    public List<ProposedCandidate> findByVacancy(String vacancyId) {
        return db.query("""
                SELECT a.application_id, a.status,
                       c.candidate_id, c.name, c.specialization, c.experience_years, c.salary_expectation
                FROM applications a
                JOIN candidates c ON c.candidate_id = a.candidate_id
                WHERE a.vacancy_id = ?
                ORDER BY length(a.application_id), a.application_id
                """,
                rs -> new ProposedCandidate(
                        rs.getString("application_id"),
                        Database.fromDbValue(ApplicationStatus.class, rs.getString("status")),
                        CandidateRepository.mapRow(rs)),
                vacancyId);
    }

    public boolean isProposed(String vacancyId, String candidateId) {
        return db.exists("SELECT 1 FROM applications WHERE vacancy_id = ? AND candidate_id = ?",
                vacancyId, candidateId);
    }

    public boolean hasStarted(String vacancyId) {
        return db.exists("SELECT 1 FROM applications WHERE vacancy_id = ? AND status = ?",
                vacancyId, Database.toDbValue(ApplicationStatus.STARTED));
    }

    public void appendHistory(String applicationId, HistoryEntry entry) {
        String fromStatus = entry.fromStatus() != null ? Database.toDbValue(entry.fromStatus()) : null;
        db.update("""
                INSERT INTO application_history
                    (application_id, from_status, to_status, actor_role, reason, changed_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                applicationId,
                fromStatus,
                Database.toDbValue(entry.toStatus()),
                Database.toDbValue(entry.actorRole()),
                entry.reason(),
                entry.changedAt().toString());
    }

    public List<HistoryEntry> findHistory(String applicationId) {
        return db.query("""
                SELECT from_status, to_status, actor_role, reason, changed_at
                FROM application_history
                WHERE application_id = ?
                ORDER BY id
                """,
                rs -> {
                    String rawFrom = rs.getString("from_status");
                    return new HistoryEntry(
                            rawFrom != null ? Database.fromDbValue(ApplicationStatus.class, rawFrom) : null,
                            Database.fromDbValue(ApplicationStatus.class, rs.getString("to_status")),
                            Database.fromDbValue(Role.class, rs.getString("actor_role")),
                            rs.getString("reason"),
                            Instant.parse(rs.getString("changed_at")));
                },
                applicationId);
    }

    public void createChecklist(String applicationId, List<ChecklistItem> items) {
        for (int i = 0; i < items.size(); i++) {
            ChecklistItem item = items.get(i);
            db.update("""
                    INSERT INTO relocation_items (application_id, item_code, item_name, completed, sort_order)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    applicationId, item.itemCode(), item.itemName(), item.completed() ? 1 : 0, i);
        }
    }

    public List<ChecklistItem> findChecklist(String applicationId) {
        return db.query("""
                SELECT item_code, item_name, completed
                FROM relocation_items
                WHERE application_id = ?
                ORDER BY sort_order
                """,
                rs -> new ChecklistItem(
                        rs.getString("item_code"),
                        rs.getString("item_name"),
                        rs.getInt("completed") != 0),
                applicationId);
    }

    public void updateChecklistItem(String applicationId, ChecklistItem item) {
        db.update("UPDATE relocation_items SET completed = ? WHERE application_id = ? AND item_code = ?",
                item.completed() ? 1 : 0, applicationId, item.itemCode());
    }
}
