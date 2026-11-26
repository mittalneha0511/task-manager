package parser;

import api.SimpleJson;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

final class OpenAiLlmClient implements LlmClient {
    private final String key;
    private final String model;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    OpenAiLlmClient(String key, String model) {
        this.key = key;
        this.model = model;
    }

    @Override
    public String complete(String prompt) throws Exception {
        var payload = Map.of("model", model, "messages", List.of(Map.of("role", "user", "content", prompt)));
        var request = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/chat/completions"))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(SimpleJson.stringify(payload)))
                .build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("Provider request failed");
        var envelope = (Map<?, ?>) SimpleJson.parse(response.body());
        var choice = (Map<?, ?>) ((List<?>) envelope.get("choices")).get(0);
        var message = (Map<?, ?>) choice.get("message");
        return (String) message.get("content");
    }
}
