package ru.hackathon.hiring.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ru.hackathon.hiring.domain.Actor;
import ru.hackathon.hiring.domain.error.ForbiddenException;
import ru.hackathon.hiring.domain.error.NotFoundException;
import ru.hackathon.hiring.domain.error.ValidationException;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class ApiServer implements AutoCloseable {

    private static final int THREADS = 8;
    private static final int MAX_BODY_BYTES = 1024 * 1024;

    private final List<Route> routes;
    private final ActorResolver actorResolver;
    private final ErrorMapper errorMapper;
    private final HttpServer server;
    private final ExecutorService executor = Executors.newFixedThreadPool(THREADS);

    public ApiServer(int port, List<Route> routes, ActorResolver actorResolver, JsonCodec json)
            throws IOException {
        this.routes = List.copyOf(routes);
        this.actorResolver = actorResolver;
        this.errorMapper = new ErrorMapper(json);
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.setExecutor(executor);
        server.createContext("/", this::serve);
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(1);
        executor.shutdown();
        try {
            if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void serve(HttpExchange exchange) throws IOException {
        try (exchange) {
            Response response = handleExchange(exchange);
            response.headers().forEach(exchange.getResponseHeaders()::set);
            byte[] body = response.body();
            exchange.sendResponseHeaders(response.status(), body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                exchange.getResponseBody().write(body);
            }
        }
    }

    private Response handleExchange(HttpExchange exchange) {
        try {
            byte[] body = readBodyLimited(exchange.getRequestBody());
            return dispatch(exchange, body);
        } catch (IOException e) {
            return errorMapper.toResponse(new ValidationException("Ошибка чтения тела запроса"));
        } catch (RuntimeException e) {
            return errorMapper.toResponse(e);
        }
    }

    private Response dispatch(HttpExchange exchange, byte[] body) {
        String method = exchange.getRequestMethod();
        String rawPath = exchange.getRequestURI().getRawPath();
        String[] segments = Route.pathSegments(rawPath);
        List<String> allowedMethods = new ArrayList<>();

        for (Route route : routes) {
            Optional<Map<String, String>> params = route.matchPath(segments);
            if (params.isEmpty()) {
                continue;
            }
            if (route.method().equals(method)) {
                Actor actor = actorResolver.resolve(exchange.getRequestHeaders());
                if (!route.roles().contains(actor.role())) {
                    throw new ForbiddenException("Операция недоступна для этой роли");
                }
                return route.handler().apply(new Request(actor, params.get(), body));
            }
            allowedMethods.add(route.method());
        }

        if (!allowedMethods.isEmpty()) {
            return errorMapper.methodNotAllowed(method, rawPath, allowedMethods);
        }
        throw new NotFoundException("Маршрут " + method + " " + rawPath + " не найден");
    }

    private static byte[] readBodyLimited(InputStream stream) throws IOException {
        byte[] chunk = stream.readNBytes(MAX_BODY_BYTES + 1);
        if (chunk.length > MAX_BODY_BYTES) {
            throw new ValidationException("Размер тела запроса превышает 1 МБ");
        }
        return chunk;
    }
}
