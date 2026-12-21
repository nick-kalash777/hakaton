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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

abstract class ApiTestBase {

    static final String RECRUITER = "recruiter";
    static final String C1 = "company:C1";
    static final String C2 = "company:C2";

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<String> TABLES = List.of(
            "companies", "vacancies", "candidates", "applications", "application_history", "relocation_items");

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
        List<String> before = databaseSnapshot();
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

    List<String> databaseSnapshot() {
        List<String> rows = new ArrayList<>();
        TABLES.forEach(table -> rows.addAll(rows("SELECT * FROM " + table)));
        return rows;
    }

    List<String> rows(String sql) {
        try (Connection connection = connect();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            List<String> rows = new ArrayList<>();
            while (result.next()) {
                List<String> cells = new ArrayList<>();
                for (int i = 1; i <= result.getMetaData().getColumnCount(); i++) {
                    cells.add(result.getString(i));
                }
                rows.add(String.join("|", cells.stream().map(String::valueOf).toList()));
            }
            return rows;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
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
