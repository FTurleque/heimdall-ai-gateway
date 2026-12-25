package io.heimdall.gateway.ollama;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Blank;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.PromptStrategy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Calls the non-streaming Ollama API. Never follows redirects, uses a proxy or retries. */
public final class OllamaAdapter implements InferencePort, GenerationPort {

    /** Place of the client text in the message template. */
    public static final String TEXT_PLACEHOLDER = "{text}";

    /**
     * Approved route and generation bounds.
     *
     * @param allowedHosts engine hosts accepted besides loopback
     * @param profile called model, owner of its instruction and its bounds
     * @param instruction system message of the operation, present only for an INJECTED model
     * @param messageTemplate user message, holding {@link #TEXT_PLACEHOLDER} once
     * @param seed seed sent with the options of an INJECTED model
     * @param keepAlive time the engine keeps the model after a call
     * @param loadTimeout longest load of the model, far above the time of a request
     */
    public record Settings(URI engine, Set<String> allowedHosts, ModelProfile profile, Optional<String> instruction,
            String messageTemplate, int seed, Duration keepAlive, Duration loadTimeout) {

        public Settings {
            allowedHosts = Set.copyOf(allowedHosts);
        }
    }

    /** The runtime has not been described by the engine yet. */
    private static final int UNKNOWN = -1;

    /** Bound of an answer, in code points. */
    private static final int MAX_ANSWER_LENGTH = 4_000;
    private static final int MAX_ENGINE_BYTES = 1 << 20;
    /** Margin for the chat template around the two messages. */
    private static final int TEMPLATE_TOKENS = 64;
    private static final Duration CONNECT_TIMEOUT = EngineHttp.CONNECT_TIMEOUT;
    /** A client text must not close the delimiter that separates it from the instruction. */
    private static final Pattern DELIMITER = Pattern.compile("<(\\s*/?\\s*article\\s*)>", Pattern.CASE_INSENSITIVE);

    private final Settings settings;
    private final ModelProfile profile;
    private final ObjectMapper json;
    private final EngineHttp http;
    /** UTF-8 length of the instruction the runtime carries, read at load and readiness time only (design D3). */
    private volatile int runtimeInstructionBytes = UNKNOWN;

    public OllamaAdapter(Settings settings, ObjectMapper json) {
        EngineAddress.check(settings.engine(), settings.profile().model(), settings.allowedHosts());
        settings.profile().requireInstructionOwner(Operations.SUMMARY, settings.instruction().isPresent());
        String template = settings.messageTemplate();
        if (!template.contains(TEXT_PLACEHOLDER)
                || template.indexOf(TEXT_PLACEHOLDER) != template.lastIndexOf(TEXT_PLACEHOLDER)) {
            throw new IllegalStateException("The message template must hold " + TEXT_PLACEHOLDER + " exactly once");
        }
        this.settings = settings;
        this.profile = settings.profile();
        this.json = json;
        this.http = new EngineHttp(settings.engine(), json);
    }

    @Override
    public Answer summarize(String text, OutputSchema schema, Duration remaining) throws InterruptedException {
        long deadline = System.nanoTime() + remaining.toNanos();
        String message = settings.messageTemplate().replace(TEXT_PLACEHOLDER, DELIMITER.matcher(text).replaceAll("‹$1›"));
        int instructionBytes = requireMatchingRuntime();
        // A token covers at least one UTF-8 byte: the byte count is a proven upper bound.
        int upperBound = instructionBytes + utf8Length(message) + TEMPLATE_TOKENS + profile.outputTokens();
        if (upperBound > profile.contextTokens()) {
            throw new GatewayFailure(Code.CONTEXT_LIMIT);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", profile.model());
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        body.put("messages", profile.messages(settings.instruction().orElse(null), message).stream()
                .map(OllamaAdapter::message).toList());
        if (profile.sendsOptions()) {
            Map<String, Object> options = new LinkedHashMap<>();
            options.put("temperature", 0);
            options.put("seed", settings.seed());
            options.put("num_ctx", profile.contextTokens());
            options.put("num_predict", profile.outputTokens());
            body.put("options", options);
        }
        if (schema != null) {
            body.put("format", schema.definition());
        }
        requireCloudDisabled(until(deadline));
        return read(post("/api/chat", body, until(deadline)), schema);
    }

    /**
     * Calls the model of the route once. The runtime is described again for each request: a route has no keeper, and
     * its model can be absent or replaced.
     */
    @Override
    public Answer generate(GenerationRoute route, GenerationRequest request, Duration remaining) throws InterruptedException {
        long deadline = System.nanoTime() + remaining.toNanos();
        requireCloudDisabled(until(deadline));
        int carried = instructionBytesOf(route.model(), until(deadline));
        if (!route.acceptsRuntime(carried > 0)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        route.requireRoom(request, carried);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", route.model());
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        body.put("messages", route.messages(request).stream().map(OllamaAdapter::message).toList());
        if (route.sendsOptions()) {
            Map<String, Object> options = new LinkedHashMap<>();
            options.put("temperature", 0);
            options.put("seed", settings.seed());
            options.put("num_ctx", route.contextTokens());
            options.put("num_predict", route.outputTokens());
            body.put("options", options);
        }
        if (request.schema() != null) {
            body.put("format", request.schema().definition());
        }
        return read(post("/api/chat", body, until(deadline)), request.schema());
    }

    /**
     * Refuses at start-up a route that would send content away.
     *
     * @throws IllegalStateException for a cloud model
     */
    public void requireLocal(GenerationRoute route) {
        EngineAddress.check(settings.engine(), route.model(), settings.allowedHosts());
    }

    @Override
    public boolean ready() {
        try {
            requireCloudDisabled(CONNECT_TIMEOUT);
            inspectRuntime(CONNECT_TIMEOUT);
            if (!profile.acceptsRuntime(runtimeInstructionBytes > 0)) {
                return false;
            }
            for (JsonNode model : tree(get("/api/ps", CONNECT_TIMEOUT)).path("models")) {
                if (profile.model().equals(model.path("name").asText())) {
                    return true;
                }
            }
            return false;
        } catch (GatewayFailure e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public void load() throws InterruptedException {
        requireCloudDisabled(CONNECT_TIMEOUT);
        inspectRuntime(settings.loadTimeout());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", profile.model());
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        // The context size must match the one of the requests, or the first of them would load the model again.
        // A profile keeps the context of its runtime.
        if (profile.sendsOptions()) {
            body.put("options", Map.of("num_ctx", profile.contextTokens()));
        }
        post("/api/generate", body, settings.loadTimeout());
    }

    /** Reads whether the runtime carries an instruction. Its text is measured, never kept nor logged. */
    private void inspectRuntime(Duration remaining) throws InterruptedException {
        runtimeInstructionBytes = describedInstructionBytes(profile.model(), remaining);
        if (runtimeInstructionBytes == UNKNOWN) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
    }

    /**
     * UTF-8 length of the instruction the runtime of a model carries, 0 when it carries none.
     *
     * @throws GatewayFailure UNAVAILABLE for a model the engine does not hold, BAD_RESPONSE for an unreadable description
     */
    private int instructionBytesOf(String model, Duration remaining) throws InterruptedException {
        int described = describedInstructionBytes(model, remaining);
        if (described == UNKNOWN) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        return described;
    }

    /** Length the engine describes for the instruction of a model, or {@link #UNKNOWN} when its description has another shape. */
    private int describedInstructionBytes(String model, Duration remaining) throws InterruptedException {
        JsonNode root = tree(post("/api/show", Map.of("model", model), remaining));
        JsonNode system = root.path("system");
        if (!root.isObject() || !(system.isMissingNode() || system.isNull() || system.isTextual())) {
            return UNKNOWN;
        }
        return system.isTextual() ? utf8Length(system.textValue().strip()) : 0;
    }

    /**
     * Refuses a runtime that contradicts the declared strategy, without calling the engine (PRS-03).
     *
     * @return UTF-8 length of the instruction the request carries, in the runtime or in the messages
     */
    private int requireMatchingRuntime() {
        int carried = runtimeInstructionBytes;
        if (carried == UNKNOWN || !profile.acceptsRuntime(carried > 0)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        return profile.strategy() == PromptStrategy.INJECTED ? utf8Length(settings.instruction().orElseThrow()) : carried;
    }

    private static Map<String, Object> message(ChatMessage message) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("role", message.role());
        entry.put("content", message.content());
        return entry;
    }

    /** A local model name can point to a remote one: only an engine with its cloud disabled keeps content here. */
    private void requireCloudDisabled(Duration remaining) throws InterruptedException {
        if (!tree(get("/api/status", remaining)).path("cloud").path("disabled").asBoolean(false)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
    }

    private byte[] get(String path, Duration remaining) throws InterruptedException {
        return http.get(path, remaining, MAX_ENGINE_BYTES);
    }

    private byte[] post(String path, Map<String, Object> body, Duration remaining) throws InterruptedException {
        return http.post(path, body, remaining, MAX_ENGINE_BYTES);
    }

    private Answer read(byte[] body, OutputSchema schema) {
        JsonNode root = tree(body);
        String content = root.path("message").path("content").asText("").strip();
        boolean complete = root.path("done").asBoolean(false) && "stop".equals(root.path("done_reason").asText());
        if (!complete || Blank.matches(content) || content.codePointCount(0, content.length()) > MAX_ANSWER_LENGTH) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        if (schema == null) {
            return new Answer.Text(content);
        }
        JsonNode output = tree(content.getBytes(StandardCharsets.UTF_8));
        if (!output.isObject()) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        Map<?, ?> decoded = json.convertValue(output, Map.class);
        if (!schema.accepts(decoded)) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        return new Answer.Structured(decoded);
    }

    private JsonNode tree(byte[] body) {
        return http.tree(body);
    }

    private static Duration until(long deadline) {
        long left = deadline - System.nanoTime();
        if (left <= 0) {
            throw new GatewayFailure(Code.TIMEOUT);
        }
        return Duration.ofNanos(left);
    }

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
