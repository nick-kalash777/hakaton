package ru.hackathon.hiring.http;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class CsvCodec {

    Response write(String fileName, List<List<String>> rows) {
        String content = rows.stream()
                .map(row -> row.stream().map(this::quote).collect(Collectors.joining(",")))
                .collect(Collectors.joining("\r\n", "", "\r\n"));
        Map<String, String> headers = Map.of(
                "Content-Type", "text/csv; charset=utf-8",
                "Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        return new Response(200, headers, content.getBytes(StandardCharsets.UTF_8));
    }

    private String quote(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
