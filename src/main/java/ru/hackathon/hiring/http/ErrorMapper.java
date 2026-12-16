package ru.hackathon.hiring.http;

import ru.hackathon.hiring.domain.error.ConflictException;
import ru.hackathon.hiring.domain.error.ForbiddenException;
import ru.hackathon.hiring.domain.error.NotFoundException;
import ru.hackathon.hiring.domain.error.ValidationException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ErrorMapper {

    private static final System.Logger LOG = System.getLogger(ErrorMapper.class.getName());

    private final JsonCodec json;

    ErrorMapper(JsonCodec json) {
        this.json = json;
    }

    Response toResponse(RuntimeException e) {
        if (e instanceof ValidationException) {
            return writeError(400, "validation_error", e.getMessage());
        }
        if (e instanceof ForbiddenException) {
            return writeError(403, "forbidden", e.getMessage());
        }
        if (e instanceof NotFoundException) {
            return writeError(404, "not_found", e.getMessage());
        }
        if (e instanceof ConflictException) {
            return writeError(409, "conflict", e.getMessage());
        }
        LOG.log(System.Logger.Level.ERROR, "Unhandled error", e);
        return writeError(500, "internal_error", "Внутренняя ошибка сервиса");
    }

    Response methodNotAllowed(String method, String path, List<String> allowedMethods) {
        Response base = writeError(405, "method_not_allowed",
                "Метод " + method + " не поддерживается для " + path);
        Map<String, String> headers = new LinkedHashMap<>(base.headers());
        headers.put("Allow", String.join(", ", allowedMethods));
        return new Response(base.status(), headers, base.body());
    }

    private Response writeError(int status, String code, String message) {
        return json.write(status, new ErrorBody(new ErrorDetails(code, message)));
    }

    private record ErrorBody(ErrorDetails error) {
    }

    private record ErrorDetails(String code, String message) {
    }
}
