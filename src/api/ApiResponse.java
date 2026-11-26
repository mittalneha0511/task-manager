package api;

public record ApiResponse(int statusCode, Object body) {
    public String toJson() { return SimpleJson.stringify(body); }
    @Override public String toString() { return statusCode + " " + toJson(); }
}
