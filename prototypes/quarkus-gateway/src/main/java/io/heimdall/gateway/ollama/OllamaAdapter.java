package io.heimdall.gateway.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.SummaryFailure;
import io.heimdall.gateway.domain.SummaryFailure.Code;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Calls the non-streaming Ollama chat API. Never follows redirects, uses a proxy or retries. */
public final class OllamaAdapter implements InferencePort {

    /**
     * Approved route and generation bounds.
     *
     * @param contextTokens context size requested from the engine
     * @param outputTokens tokens reserved for the answer
     */
    public record Settings(URI engine, String model, String instruction, int contextTokens, int outputTokens, int seed) {
    }

    private static final int MAX_SUMMARY_LENGTH = 4_000;
    /** Margin for the chat template around the two messages. */
    private static final int TEMPLATE_TOKENS = 64;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);

    private final Settings settings;
    private final ObjectMapper json;
    private final HttpClient client;

    public OllamaAdapter(Settings settings, ObjectMapper json) {
        this.settings = settings;
        this.json = json;
        this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER).proxy(HttpClient.Builder.NO_PROXY).build();
    }

    @Override
    public String summarize(String text, Duration remaining) throws InterruptedException {
        // A token covers at least one UTF-8 byte: the byte count is a proven upper bound.
        int upperBound = utf8Length(settings.instruction()) + utf8Length(text) + TEMPLATE_TOKENS + settings.outputTokens();
        if (upperBound > settings.contextTokens()) {
            throw new SummaryFailure(Code.CONTEXT_LIMIT);
        }
        Map<String, Object> body = Map.of("model", settings.model(), "stream", false,
                "messages", List.of(Map.of("role", "system", "content", settings.instruction()), Map.of("role", "user", "content", text)),
                "options", Map.of("temperature", 0, "seed", settings.seed(), "num_ctx", settings.contextTokens(),
                        "num_predict", settings.outputTokens()));
        try {
            HttpRequest request = HttpRequest.newBuilder(settings.engine().resolve("/api/chat"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build();
            return read(send(request, remaining));
        } catch (JsonProcessingException e) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        } catch (IOException e) {
            throw new SummaryFailure(Code.UNAVAILABLE);
        } catch (TimeoutException e) {
            throw new SummaryFailure(Code.TIMEOUT);
        }
    }

    @Override
    public boolean ready() {
        try {
            HttpRequest request = HttpRequest.newBuilder(settings.engine().resolve("/api/tags")).GET().build();
            for (JsonNode model : json.readTree(send(request, CONNECT_TIMEOUT)).path("models")) {
                if (settings.model().equals(model.path("name").asText())) {
                    return true;
                }
            }
            return false;
        } catch (IOException | TimeoutException | SummaryFailure e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private byte[] send(HttpRequest request, Duration remaining) throws IOException, InterruptedException, TimeoutException {
        CompletableFuture<HttpResponse<byte[]>> exchange = client.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
        try {
            HttpResponse<byte[]> response = exchange.get(remaining.toNanos(), TimeUnit.NANOSECONDS);
            if (response.statusCode() != 200) {
                throw new SummaryFailure(Code.UNAVAILABLE);
            }
            return response.body();
        } catch (ExecutionException e) {
            throw new IOException("Engine exchange failed", e.getCause());
        } finally {
            // Aborts the transport on timeout or interruption; no effect once completed.
            exchange.cancel(true);
        }
    }

    private String read(byte[] body) throws IOException {
        JsonNode root = json.readTree(body);
        String summary = root.path("message").path("content").asText("").strip();
        boolean complete = root.path("done").asBoolean(false) && "stop".equals(root.path("done_reason").asText());
        if (!complete || summary.isEmpty() || summary.length() > MAX_SUMMARY_LENGTH) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        }
        return summary;
    }

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
