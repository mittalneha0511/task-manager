package exception;

import java.util.List;

public final class NotFoundException extends ApiException {
    public NotFoundException(String message) {
        super(404, "NOT_FOUND", message, List.of());
    }
}
