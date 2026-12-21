package ru.hackathon.hiring.persistence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseTest {

    @TempDir
    Path directory;

    private Database db;

    @BeforeEach
    void createDatabase() {
        db = new Database(directory.resolve("test.db"));
        db.initialize();
    }

    @Test
    void rollsBackAllChangesOnFailure() {
        assertThrows(IllegalStateException.class, () -> db.inWriteTransaction(() -> {
            db.update("INSERT INTO companies VALUES ('C3', 'Гамма')");
            throw new IllegalStateException("fail");
        }));

        assertEquals(2, countCompanies());
    }

    @Test
    void enforcesForeignKeys() {
        assertThrows(PersistenceException.class, () -> db.inWriteTransaction(() -> {
            db.update("INSERT INTO applications VALUES ('A1', 'V99', 'K99', 'proposed')");
            return null;
        }));
    }

    @Test
    void migratesLegacyAmountsWithoutLosingLinkedApplications() {
        db.inWriteTransaction(() -> {
            db.update("DROP TABLE vacancies");
            db.update("DROP TABLE candidates");
            db.update("""
                    CREATE TABLE vacancies (vacancy_id TEXT PRIMARY KEY, company_id TEXT, title TEXT,
                        specialization TEXT, min_experience_years INTEGER,
                        salary_budget_max TEXT CHECK (CAST(salary_budget_max AS REAL) > 0), status TEXT)
                    """);
            db.update("""
                    CREATE TABLE candidates (candidate_id TEXT PRIMARY KEY, name TEXT, specialization TEXT,
                        experience_years INTEGER, salary_expectation TEXT CHECK (CAST(salary_expectation AS REAL) > 0))
                    """);
            db.update("INSERT INTO vacancies VALUES ('V9','C2','Dev','Go',1,'120000.5','open')");
            db.update("INSERT INTO candidates VALUES ('K9','Иван','Go',2,'110000.1')");
            db.update("INSERT INTO applications VALUES ('A9','V9','K9','proposed')");
            return null;
        });

        db.initialize();
        db.inWriteTransaction(() -> {
            assertEquals("120000.5|110000.1", db.queryFirst("""
                    SELECT v.salary_budget_max, c.salary_expectation FROM applications a
                    JOIN vacancies v ON v.vacancy_id = a.vacancy_id
                    JOIN candidates c ON c.candidate_id = a.candidate_id WHERE a.application_id = 'A9'
                    """, rs -> rs.getString(1) + "|" + rs.getString(2)).orElseThrow());
            db.update("UPDATE vacancies SET salary_budget_max = '1E-500' WHERE vacancy_id = 'V9'");
            db.update("UPDATE candidates SET salary_expectation = '1E-500' WHERE candidate_id = 'K9'");
            return null;
        });
        db.initialize();
        assertEquals(1, db.inReadTransaction(() -> db.queryFirst("""
                SELECT count(*) FROM applications a
                JOIN vacancies v ON v.vacancy_id = a.vacancy_id
                JOIN candidates c ON c.candidate_id = a.candidate_id
                WHERE v.salary_budget_max = '1E-500' AND c.salary_expectation = '1E-500'
                """, rs -> rs.getInt(1)).orElseThrow()));
    }

    @Test
    void seedsOnlyEmptyDatabase() {
        db.inWriteTransaction(() -> {
            db.update("UPDATE vacancies SET status = 'closed' WHERE vacancy_id = 'V1'");
            return null;
        });

        db.initialize();

        assertEquals(2, countCompanies());
        assertEquals("closed", db.inReadTransaction(() -> db.queryFirst(
                "SELECT status FROM vacancies WHERE vacancy_id = 'V1'", rs -> rs.getString(1)).orElseThrow()));
    }

    @Test
    void forbidsNestedTransactionsWithoutCorruptingOuterTransaction() {
        db.inWriteTransaction(() -> {
            db.update("INSERT INTO companies VALUES ('C3', 'Гамма')");
            assertThrows(IllegalStateException.class, () -> db.inReadTransaction(() -> 1));
            assertThrows(IllegalStateException.class, () -> db.inWriteTransaction(() -> null));
            assertEquals("Гамма", db.queryFirst(
                    "SELECT name FROM companies WHERE company_id = 'C3'", rs -> rs.getString(1)).orElseThrow());
            return null;
        });

        assertEquals(3, countCompanies());
    }

    private int countCompanies() {
        return db.inReadTransaction(() -> db.queryFirst(
                "SELECT COUNT(*) FROM companies", rs -> rs.getInt(1)).orElseThrow());
    }
}
