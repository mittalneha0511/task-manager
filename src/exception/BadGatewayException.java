package exception;

import java.util.List;

public final class BadGatewayException extends ApiException {
    public BadGatewayException(String message) {
        super(502, "BAD_GATEWAY", message, List.of());
    }
}
