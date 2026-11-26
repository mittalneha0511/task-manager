package exception;

import java.util.List;

public final class ServiceUnavailableException extends ApiException {
    public ServiceUnavailableException(String message) {
        super(503, "SERVICE_UNAVAILABLE", message, List.of());
    }
}
