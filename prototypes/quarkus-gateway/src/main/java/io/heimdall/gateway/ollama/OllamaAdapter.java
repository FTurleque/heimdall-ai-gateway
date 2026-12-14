package io.heimdall.gateway.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.SummaryFailure;
import io.heimdall.gateway.domain.SummaryFailure.Code;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/** Calls the non-streaming Ollama API. Never follows redirects, uses a proxy or retries. */
public final class OllamaAdapter implements InferencePort {

    /** Place of the client text in the message template. */
    public static final String TEXT_PLACEHOLDER = "{text}";

    /**
     * Approved route and generation bounds.
     *
     * @param instruction system message, fixed by the server
     * @param messageTemplate user message, holding {@link #TEXT_PLACEHOLDER} once
     * @param allowedHosts engine hosts accepted besides loopback
     * @param contextTokens context size requested from the engine
     * @param outputTokens tokens reserved for the answer
     * @param keepAlive time the engine keeps the model after a call
     * @param loadTimeout longest load of the model, far above the time of a request
     */
    public record Settings(URI engine, Set<String> allowedHosts, String model, String instruction, String messageTemplate,
            int contextTokens, int outputTokens, int seed, Duration keepAlive, Duration loadTimeout) {

        public Settings {
            allowedHosts = Set.copyOf(allowedHosts);
        }
    }

    private static final int MAX_ANSWER_LENGTH = 4_000;
    private static final int MAX_ENGINE_BYTES = 1 << 20;
    /** Margin for the chat template around the two messages. */
    private static final int TEMPLATE_TOKENS = 64;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    /** A client text must not close the delimiter that separates it from the instruction. */
    private static final Pattern DELIMITER = Pattern.compile("<(\\s*/?\\s*article\\s*)>", Pattern.CASE_INSENSITIVE);

    private final Settings settings;
    private final ObjectMapper json;
    private final HttpClient client;

    public OllamaAdapter(Settings settings, ObjectMapper json) {
        EngineAddress.check(settings.engine(), settings.model(), settings.allowedHosts());
        String template = settings.messageTemplate();
        if (!template.contains(TEXT_PLACEHOLDER)
                || template.indexOf(TEXT_PLACEHOLDER) != template.lastIndexOf(TEXT_PLACEHOLDER)) {
            throw new IllegalStateException("The message template must hold " + TEXT_PLACEHOLDER + " exactly once");
        }
        this.settings = settings;
        this.json = json;
        this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER).proxy(HttpClient.Builder.NO_PROXY).build();
    }

    @Override
    public Answer summarize(String text, OutputSchema schema, Duration remaining) throws InterruptedException {
        long deadline = System.nanoTime() + remaining.toNanos();
        String message = settings.messageTemplate().replace(TEXT_PLACEHOLDER, DELIMITER.matcher(text).replaceAll("‹$1›"));
        // A token covers at least one UTF-8 byte: the byte count is a proven upper bound.
        int upperBound = utf8Length(settings.instruction()) + utf8Length(message) + TEMPLATE_TOKENS + settings.outputTokens();
        if (upperBound > settings.contextTokens()) {
            throw new SummaryFailure(Code.CONTEXT_LIMIT);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.model());
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        body.put("messages", List.of(Map.of("role", "system", "content", settings.instruction()),
                Map.of("role", "user", "content", message)));
        body.put("options", Map.of("temperature", 0, "seed", settings.seed(), "num_ctx", settings.contextTokens(),
                "num_predict", settings.outputTokens()));
        if (schema != null) {
            body.put("format", schema.definition());
        }
        requireCloudDisabled(until(deadline));
        return read(post("/api/chat", body, until(deadline)), schema);
    }

    @Override
    public boolean ready() {
        try {
            requireCloudDisabled(CONNECT_TIMEOUT);
            for (JsonNode model : tree(get("/api/ps", CONNECT_TIMEOUT)).path("models")) {
                if (settings.model().equals(model.path("name").asText())) {
                    return true;
                }
            }
            return false;
        } catch (SummaryFailure e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public void load() throws InterruptedException {
        requireCloudDisabled(CONNECT_TIMEOUT);
        // The context size must match the one of the requests, or the first of them would load the model again.
        post("/api/generate", Map.of("model", settings.model(), "stream", false, "keep_alive", settings.keepAlive().toSeconds(),
                "options", Map.of("num_ctx", settings.contextTokens())), settings.loadTimeout());
    }

    /** A local model name can point to a remote one: only an engine with its cloud disabled keeps content here. */
    private void requireCloudDisabled(Duration remaining) throws InterruptedException {
        if (!tree(get("/api/status", remaining)).path("cloud").path("disabled").asBoolean(false)) {
            throw new SummaryFailure(Code.UNAVAILABLE);
        }
    }

    private byte[] get(String path, Duration remaining) throws InterruptedException {
        return send(HttpRequest.newBuilder(settings.engine().resolve(path)).GET().build(), remaining);
    }

    private byte[] post(String path, Map<String, Object> body, Duration remaining) throws InterruptedException {
        try {
            return send(HttpRequest.newBuilder(settings.engine().resolve(path)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build(), remaining);
        } catch (JsonProcessingException e) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        }
    }

    private byte[] send(HttpRequest request, Duration remaining) throws InterruptedException {
        CompletableFuture<HttpResponse<byte[]>> exchange =
                client.sendAsync(request, info -> new BoundedBody(MAX_ENGINE_BYTES));
        try {
            HttpResponse<byte[]> response = exchange.get(remaining.toNanos(), TimeUnit.NANOSECONDS);
            if (response.statusCode() != 200) {
                throw new SummaryFailure(Code.UNAVAILABLE);
            }
            return response.body();
        } catch (ExecutionException e) {
            throw new SummaryFailure(tooLarge(e) ? Code.BAD_RESPONSE : Code.UNAVAILABLE);
        } catch (TimeoutException e) {
            throw new SummaryFailure(Code.TIMEOUT);
        } finally {
            // Aborts the transport on timeout or interruption; no effect once completed.
            exchange.cancel(true);
        }
    }

    private Answer read(byte[] body, OutputSchema schema) {
        JsonNode root = tree(body);
        String content = root.path("message").path("content").asText("").strip();
        boolean complete = root.path("done").asBoolean(false) && "stop".equals(root.path("done_reason").asText());
        if (!complete || content.isEmpty() || content.length() > MAX_ANSWER_LENGTH) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        }
        if (schema == null) {
            return new Answer.Text(content);
        }
        JsonNode output = tree(content.getBytes(StandardCharsets.UTF_8));
        if (!output.isObject()) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        }
        Map<?, ?> decoded = json.convertValue(output, Map.class);
        if (!schema.accepts(decoded)) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        }
        return new Answer.Structured(decoded);
    }

    private JsonNode tree(byte[] body) {
        try {
            return json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
        } catch (IOException e) {
            throw new SummaryFailure(Code.BAD_RESPONSE);
        }
    }

    private static Duration until(long deadline) {
        long left = deadline - System.nanoTime();
        if (left <= 0) {
            throw new SummaryFailure(Code.TIMEOUT);
        }
        return Duration.ofNanos(left);
    }

    private static boolean tooLarge(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (BoundedBody.TOO_LARGE.equals(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
