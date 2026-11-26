package api;

import exception.ApiException;
import java.util.List;
import java.util.Map;

public final class ErrorResponseFactory {
    private ErrorResponseFactory() {}

    public static ApiResponse from(ApiException error) {
        var details = error.details().stream()
                .map(issue -> Map.of("field", issue.field(), "issue", issue.issue())).toList();
        return create(error.status(), error.code(), error.getMessage(), details);
    }

    public static ApiResponse internal() {
        return create(500, "INTERNAL_ERROR", "Unexpected service error", List.of());
    }

    private static ApiResponse create(int status, String code, String message, List<?> details) {
        return new ApiResponse(status, Map.of("error", Map.of(
                "code", code, "message", message, "details", details)));
    }
}
