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
