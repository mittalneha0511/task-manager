package parser;

import exception.ServiceUnavailableException;

public final class ParserFactory {
    public record Strategies(TaskParser parser, BreakdownStrategy breakdown) {}

    private ParserFactory() {}

    public static Strategies fromEnvironment(boolean offline) {
        if (offline) return new Strategies(new RuleBasedTaskParser(), new RuleBasedBreakdownStrategy());
        String key = System.getenv("LLM_API_KEY");
        if (key == null || key.isBlank()) return withClient(prompt -> {
            throw new ServiceUnavailableException("LLM_API_KEY is missing");
        });
        String model = System.getenv("LLM_MODEL");
        return withClient(new OpenAiLlmClient(key, model == null || model.isBlank() ? "gpt-4o-mini" : model));
    }

    public static Strategies withClient(LlmClient client) {
        return new Strategies(new LlmTaskParser(client), new LlmBreakdownStrategy(client));
    }
}
