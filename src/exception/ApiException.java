package exception;

import java.util.List;

public abstract class ApiException extends RuntimeException {
    public record Issue(String field, String issue) {}

    private final int status;
    private final String code;
    private final List<Issue> details;

    protected ApiException(int status, String code, String message, List<Issue> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = List.copyOf(details);
    }

    public int status() { return status; }
    public String code() { return code; }
    public List<Issue> details() { return details; }
}
