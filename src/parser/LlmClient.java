package parser;

@FunctionalInterface
public interface LlmClient {
    String complete(String prompt) throws Exception;
}
