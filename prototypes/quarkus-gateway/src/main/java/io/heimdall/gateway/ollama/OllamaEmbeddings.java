package io.heimdall.gateway.ollama;

import static io.heimdall.gateway.ollama.Deadlines.until;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelLoad;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Calls the Ollama vector API. Never truncates a text, follows redirects, uses a proxy or retries. */
public final class OllamaEmbeddings implements EmbeddingPort {

    /**
     * Approved route.
     *
     * @param allowedHosts engine hosts accepted besides loopback
     * @param model name of the vector model in the engine
     */
    public record Settings(URI engine, Set<String> allowedHosts, String model) {

        public Settings {
            allowedHosts = Set.copyOf(allowedHosts);
        }
    }

    private static final String PRODUCT = "ollama";
    /** A batch of 32 texts of 1 024 numbers each stays far below this bound. */
    private static final int MAX_VECTORS_BYTES = 8 << 20;
    private static final Pattern HEX_DIGEST = Pattern.compile("[0-9a-f]{64}");
    /** The two refusals of a text above the context that engines have been seen to give. */
    private static final List<String> OVERFLOW_LABELS =
            List.of("input length exceeds the context length", "input exceeds maximum context length");

    private final Settings settings;
    private final EngineHttp http;
    private final EngineModels models;

    public OllamaEmbeddings(Settings settings, ObjectMapper json) {
        EngineAddress.check(settings.engine(), settings.model(), settings.allowedHosts());
        this.settings = settings;
        this.http = new EngineHttp(settings.engine(), json);
        this.models = new EngineModels(http);
    }

    @Override
    public EngineIdentity identity(Duration remaining) throws InterruptedException {
        long deadline = Deadlines.in(remaining);
        models.requireCloudDisabled(until(deadline));
        String digest = models.digest(settings.model(), until(deadline)).orElseThrow(() -> new GatewayFailure(Code.UNAVAILABLE));
        String version = models.version(until(deadline));
        try {
            return new EngineIdentity(PRODUCT, version, HEX_DIGEST.matcher(digest).matches() ? "sha256:" + digest : digest);
        } catch (IllegalArgumentException e) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
    }

    @Override
    public boolean holdsModel(Duration remaining) throws InterruptedException {
        return models.digest(settings.model(), remaining).isPresent();
    }

    /** The engine loads the model for an empty batch, and computes no vector. */
    @Override
    public ModelLoad modelLoad() {
        return new EngineLoad(http, models, settings.model(), 0, "/api/embed", Map.of("model", settings.model(), "input", List.of()));
    }

    @Override
    public List<List<Double>> embed(List<String> texts, Duration remaining) throws InterruptedException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", settings.model());
        body.put("input", texts);
        body.put("truncate", false);
        EngineHttp.Reply reply = http.postForReply("/api/embed", body, remaining, MAX_VECTORS_BYTES);
        return switch (reply.status()) {
            case 200 -> vectors(http.tree(reply.body()));
            case 400, 413 -> throw new GatewayFailure(overflow(reply.body()) ? Code.CONTEXT_LIMIT : Code.BAD_RESPONSE);
            default -> throw new GatewayFailure(Code.UNAVAILABLE);
        };
    }

    private static List<List<Double>> vectors(JsonNode root) {
        JsonNode embeddings = root.path("embeddings");
        if (!embeddings.isArray()) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        List<List<Double>> vectors = new ArrayList<>();
        for (JsonNode vector : embeddings) {
            if (!vector.isArray()) {
                throw new GatewayFailure(Code.BAD_RESPONSE);
            }
            List<Double> values = new ArrayList<>(vector.size());
            for (JsonNode value : vector) {
                if (!value.isNumber()) {
                    throw new GatewayFailure(Code.BAD_RESPONSE);
                }
                values.add(value.doubleValue());
            }
            vectors.add(values);
        }
        return vectors;
    }

    /** Recognises the refusal of a text above the context; the answer is read, never kept. */
    private boolean overflow(byte[] body) {
        try {
            String message = http.tree(body).path("error").asText("").toLowerCase(Locale.ROOT);
            return OVERFLOW_LABELS.stream().anyMatch(message::contains);
        } catch (GatewayFailure unreadable) {
            return false;
        }
    }
}
