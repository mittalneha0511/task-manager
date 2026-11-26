package exception;

import java.util.List;

public final class ConflictException extends ApiException {
    public ConflictException(String message) {
        super(422, "IDEMPOTENCY_CONFLICT", message, List.of());
    }
}
