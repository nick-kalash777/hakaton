package ru.hackathon.hiring;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import ru.hackathon.hiring.http.ApiServer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

abstract class ApiTestBase {

    static final String RECRUITER = "recruiter";
    static final String C1 = "company:C1";
    static final String C2 = "company:C2";

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<String, String> PRIMARY_KEYS = Map.of(
            "companies", "company_id", "vacancies", "vacancy_id", "candidates", "candidate_id",
            "applications", "application_id", "application_history", "id",
            "relocation_items", "application_id, item_code");

    @TempDir
    Path directory;

    private ApiServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HiringApplication.start(databaseFile(), 0);
    }

    @AfterEach
    void stopServer() {
        server.close();
    }

    void restartServer() throws IOException {
        stopServer();
        startServer();
    }

    ApiResponse get(String actor, String path) {
        return send(actor, "GET", path, "");
    }

    ApiResponse post(String actor, String path, String body) {
        return send(actor, "POST", path, body);
    }

    ApiResponse post(String actor, String path) {
        return send(actor, "POST", path, "");
    }

    ApiResponse patch(String actor, String path, String body) {
        return send(actor, "PATCH", path, body);
    }

    ApiResponse send(String actor, String method, String path, String body, String... extraHeaders) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path))
                .method(method, HttpRequest.BodyPublishers.ofString(body));
        if (!body.isEmpty()) {
            request.header("Content-Type", "application/json");
        }
        String[] identity = actor.split(":");
        if (!identity[0].isEmpty()) {
            request.header("X-Role", identity[0]);
        }
        if (identity.length > 1) {
            request.header("X-Company-Id", identity[1]);
        }
        if (extraHeaders.length > 0) {
            request.headers(extraHeaders);
        }
        try {
            HttpResponse<String> response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new ApiResponse(response.statusCode(), response.headers(), response.body());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    void assertRejectedWithoutChanges(int status, String actor, String method, String path, String body,
            String... extraHeaders) {
        var before = databaseSnapshot();
        ApiResponse response = send(actor, method, path, body, extraHeaders);
        assertEquals(status, response.status(), method + " " + path + " " + body + " -> " + response.body());
        assertFalse(response.json().at("/error/message").asText().isBlank());
        assertEquals(before, databaseSnapshot());
    }

    JsonNode parseJson(String raw) {
        try {
            return MAPPER.readTree(raw);
        } catch (IOException e) {
            throw new IllegalStateException(raw, e);
        }
    }

    Map<String, List<List<Object>>> databaseSnapshot() {
        Map<String, List<List<Object>>> snapshot = new HashMap<>();
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            for (var table : PRIMARY_KEYS.entrySet()) {
                String sql = "SELECT * FROM " + table.getKey() + " ORDER BY " + table.getValue();
                snapshot.put(table.getKey(), readRows(statement, sql));
            }
            return snapshot;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    List<String> rows(String sql) {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            return readRows(statement, sql).stream()
                    .map(row -> String.join("|", row.stream().map(String::valueOf).toList()))
                    .toList();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<List<Object>> readRows(Statement statement, String sql) throws SQLException {
        try (ResultSet result = statement.executeQuery(sql)) {
            int columns = result.getMetaData().getColumnCount();
            List<List<Object>> rows = new ArrayList<>();
            while (result.next()) {
                List<Object> cells = new ArrayList<>(columns);
                for (int i = 1; i <= columns; i++) {
                    cells.add(result.getObject(i));
                }
                rows.add(cells);
            }
            return rows;
        }
    }

    void execute(String sql) {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    Path databaseFile() {
        return directory.resolve("test.db");
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + databaseFile());
    }

    record ApiResponse(int status, HttpHeaders headers, String body) {

        String header(String name) {
            return headers.firstValue(name).orElse("");
        }

        JsonNode json() {
            try {
                return MAPPER.readTree(body);
            } catch (IOException e) {
                throw new IllegalStateException(body, e);
            }
        }

        String text(String pointer) {
            return json().at(pointer).asText();
        }
    }
}
