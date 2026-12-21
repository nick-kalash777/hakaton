package ru.hackathon.hiring.persistence;

import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

public final class Database {

    private static final int BUSY_TIMEOUT_MILLIS = 5000;
    private static final List<String> REBUILT_TABLES = List.of(
            "companies", "vacancies", "candidates", "application_history", "relocation_items");

    private final SQLiteDataSource readDataSource;
    private final SQLiteDataSource writeDataSource;
    private final ThreadLocal<Connection> currentConnection = new ThreadLocal<>();

    public Database(Path databaseFile) {
        String url = "jdbc:sqlite:" + databaseFile;
        this.readDataSource = createDataSource(url, SQLiteConfig.TransactionMode.DEFERRED);
        this.writeDataSource = createDataSource(url, SQLiteConfig.TransactionMode.IMMEDIATE);
    }

    public void initialize() {
        enableWalMode();
        inWriteTransaction(() -> {
            initializeSchema();
            if (!exists("SELECT 1 FROM companies LIMIT 1")) {
                runSqlScript("/seed.sql");
            }
            return null;
        });
    }

    private void initializeSchema() {
        int version = queryFirst("PRAGMA user_version", rs -> rs.getInt(1)).orElseThrow();
        boolean migrate = version == 0 && exists(
                "SELECT 1 FROM sqlite_schema WHERE type = 'table' AND name = 'vacancies'");
        if (migrate) {
            update("PRAGMA defer_foreign_keys = ON");
            for (String table : REBUILT_TABLES) {
                update("CREATE TEMP TABLE old_" + table + " AS SELECT * FROM " + table);
                update("DROP TABLE " + table);
            }
        }
        runSqlScript("/schema.sql");
        if (migrate) {
            for (String table : REBUILT_TABLES) {
                update("INSERT INTO " + table + " SELECT * FROM old_" + table);
            }
        }
        if (version == 0) {
            update("PRAGMA user_version = 1");
        }
    }

    public <T> T inReadTransaction(Supplier<T> work) {
        return inTransaction(readDataSource, work);
    }

    public <T> T inWriteTransaction(Supplier<T> work) {
        return inTransaction(writeDataSource, work);
    }

    void update(String sql, Object... params) {
        try (PreparedStatement stmt = prepare(sql, params)) {
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new PersistenceException("Database write failed", e);
        }
    }

    <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement stmt = prepare(sql, params); ResultSet rs = stmt.executeQuery()) {
            List<T> rows = new ArrayList<>();
            while (rs.next()) {
                rows.add(mapper.map(rs));
            }
            return rows;
        } catch (SQLException e) {
            throw new PersistenceException("Database read failed", e);
        }
    }

    <T> Optional<T> queryFirst(String sql, RowMapper<T> mapper, Object... params) {
        try (PreparedStatement stmt = prepare(sql, params); ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? Optional.ofNullable(mapper.map(rs)) : Optional.empty();
        } catch (SQLException e) {
            throw new PersistenceException("Database read failed", e);
        }
    }

    boolean exists(String sql, Object... params) {
        return queryFirst(sql, rs -> Boolean.TRUE, params).isPresent();
    }

    String nextId(String table, String idColumn, String prefix) {
        String sql = "SELECT COALESCE(MAX(CAST(substr(" + idColumn + ", " + (prefix.length() + 1)
                + ") AS INTEGER)), 0) + 1 FROM " + table;
        return queryFirst(sql, rs -> prefix + rs.getLong(1)).orElseThrow();
    }

    static String toDbValue(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    static <E extends Enum<E>> E fromDbValue(Class<E> type, String value) {
        return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
    }

    private <T> T inTransaction(SQLiteDataSource dataSource, Supplier<T> work) {
        if (currentConnection.get() != null) {
            throw new IllegalStateException("Nested transactions are not supported");
        }
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            currentConnection.set(connection);
            try {
                T result = work.get();
                connection.commit();
                return result;
            } catch (Throwable t) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    t.addSuppressed(rollbackEx);
                }
                throw t;
            } finally {
                currentConnection.remove();
            }
        } catch (SQLException e) {
            throw new PersistenceException("Transaction failed", e);
        }
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        Connection connection = currentConnection.get();
        if (connection == null) {
            throw new IllegalStateException("Database access outside of a transaction");
        }
        PreparedStatement stmt = connection.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) {
            stmt.setObject(i + 1, params[i]);
        }
        return stmt;
    }

    private void runSqlScript(String resource) {
        for (String statement : readResource(resource).split(";")) {
            if (!statement.isBlank()) {
                update(statement);
            }
        }
    }

    private String readResource(String resource) {
        try (InputStream stream = Database.class.getResourceAsStream(resource)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void enableWalMode() {
        try (Connection connection = writeDataSource.getConnection();
                Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode = WAL");
        } catch (SQLException e) {
            throw new PersistenceException("Failed to enable WAL mode", e);
        }
    }

    private static SQLiteDataSource createDataSource(String url, SQLiteConfig.TransactionMode mode) {
        SQLiteConfig config = new SQLiteConfig();
        config.setTransactionMode(mode);
        config.enforceForeignKeys(true);
        config.setBusyTimeout(BUSY_TIMEOUT_MILLIS);
        config.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
        SQLiteDataSource ds = new SQLiteDataSource(config);
        ds.setUrl(url);
        return ds;
    }

    @FunctionalInterface
    interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }
}
