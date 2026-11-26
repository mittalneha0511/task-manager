package exception;

import java.util.List;

public final class ValidationException extends ApiException {
    public ValidationException(List<Issue> details) {
        super(400, "VALIDATION_ERROR", "Validation failed", details);
    }

    public ValidationException(String field, String issue) {
        this(List.of(new Issue(field, issue)));
    }
}
