package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.Role;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

public final class Route {

    private static final Pattern ESCAPE = Pattern.compile("%([0-9a-fA-F]{2})");

    private final String method;
    private final String[] segments;
    private final Set<Role> roles;
    private final Function<Request, Response> handler;

    Route(String method, String template, Set<Role> roles, Function<Request, Response> handler) {
        this.method = method;
        this.segments = template.split("/", -1);
        this.roles = roles;
        this.handler = handler;
    }

    String method() {
        return method;
    }

    Set<Role> roles() {
        return roles;
    }

    Function<Request, Response> handler() {
        return handler;
    }

    static String[] pathSegments(String rawPath) {
        String path = ESCAPE.matcher(rawPath).replaceAll(match -> {
            char c = (char) Integer.parseInt(match.group(1), 16);
            boolean unreserved = c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z'
                    || c >= '0' && c <= '9' || "-._~".indexOf(c) >= 0;
            return unreserved ? String.valueOf(c) : match.group();
        });
        return path.split("/", -1);
    }

    Optional<Map<String, String>> matchPath(String[] actual) {
        if (segments.length != actual.length) {
            return Optional.empty();
        }
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < segments.length; i++) {
            String expected = segments[i];
            if (expected.startsWith("{") && expected.endsWith("}")) {
                if (actual[i].isEmpty()) {
                    return Optional.empty();
                }
                params.put(expected.substring(1, expected.length() - 1), actual[i]);
            } else if (!expected.equals(actual[i])) {
                return Optional.empty();
            }
        }
        return Optional.of(params);
    }
}
