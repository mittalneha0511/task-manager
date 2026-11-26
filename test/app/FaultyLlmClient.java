package app;

import parser.LlmClient;
import java.io.IOException;

final class FaultyLlmClient implements LlmClient {
    private final String reply;

    FaultyLlmClient(String reply) { this.reply = reply; }

    @Override
    public String complete(String prompt) throws IOException {
        if (reply == null) throw new IOException("Simulated provider failure");
        return reply;
    }
}
