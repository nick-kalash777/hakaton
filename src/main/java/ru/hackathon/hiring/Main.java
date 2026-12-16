package ru.hackathon.hiring;

import ru.hackathon.hiring.http.ApiServer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws IOException {
        Map<String, String> env = System.getenv();
        int port = Integer.parseInt(env.getOrDefault("PORT", "8080"));
        Path databaseFile = Path.of(env.getOrDefault("DB_PATH", "data/hiring.db"));

        ApiServer server = HiringApplication.start(databaseFile, port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "http-shutdown"));
        System.getLogger(Main.class.getName()).log(System.Logger.Level.INFO,
                "Service started: http://localhost:" + server.port() + ", database: " + databaseFile.toAbsolutePath());
    }
}
