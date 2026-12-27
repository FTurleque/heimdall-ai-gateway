package io.heimdall.gateway.ollama;

import static io.heimdall.gateway.ollama.Deadlines.until;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Blank;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.FragmentSink;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.InputBound;
import io.heimdall.gateway.domain.InstructionCounts;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.StreamEnd;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;

/** Calls the Ollama API, for a whole answer or one read line by line. Never follows redirects, uses a proxy or retries. */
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
     */
    public record Settings(URI engine, Set<String> allowedHosts, ModelProfile profile, Optional<String> instruction,
            String messageTemplate, int seed, Duration keepAlive) {

        public Settings {
            allowedHosts = Set.copyOf(allowedHosts);
        }
    }

    /** The runtime has not been described by the engine yet. */
    private static final int UNKNOWN = -1;

    /** Bound of a summary without the blanks at its edges, in code points. The contract publishes it. */
    private static final int MAX_SUMMARY_LENGTH = 4_000;
    /** Bound of an engine answer in bytes, for an output up to {@link GenerationRoute#COMMON_OUTPUT_LENGTH}. */
    private static final int MAX_ENGINE_BYTES = 1 << 20;
    /** Bytes of a streamed line that carries one code point, with room for a long model name. */
    private static final int LINE_BYTES = 256;
    private static final Duration CONNECT_TIMEOUT = EngineHttp.CONNECT_TIMEOUT;
    /** A client text must not close the delimiter that separates it from the instruction. */
    private static final Pattern DELIMITER = Pattern.compile("<(\\s*/?\\s*article\\s*)>", Pattern.CASE_INSENSITIVE);

    private final Settings settings;
    private final ModelProfile profile;
    private final ObjectMapper json;
    private final EngineHttp http;
    private final EngineModels models;
    private final RuntimeCheck runtimes;
    private final InstructionCounts counts;
    /** UTF-8 length of the instruction the runtime carries, read at load and readiness time only (design D3). */
    private volatile int runtimeInstructionBytes = UNKNOWN;

    public OllamaAdapter(Settings settings, ObjectMapper json, InstructionCounts counts) {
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
        this.models = new EngineModels(http);
        this.runtimes = new RuntimeCheck(models);
        this.counts = counts;
    }

    @Override
    public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) throws InterruptedException {
        long deadline = Deadlines.in(remaining);
        String message = settings.messageTemplate().replace(TEXT_PLACEHOLDER, DELIMITER.matcher(text).replaceAll("‹$1›"));
        int carried = requireMatchingRuntime();
        int sent = utf8Length(message) + settings.instruction().map(OllamaAdapter::utf8Length).orElse(0);
        requireRoom(new InputBound(profile.contextTokens(), profile.outputTokens())
                .decide(sent, 1, carried, counts.tokens(profile)), Optional.of(profile));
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
        models.requireCloudDisabled(until(deadline));
        runtimes.require(profile, deadline);
        loading.await(summaryLoad());
        return read(post("/api/chat", body, until(deadline)), schema, MAX_SUMMARY_LENGTH);
    }

    /**
     * Calls the model of the route once. The runtime is compared and described again for each request: a route has no
     * keeper, and its model can be absent or replaced.
     */
    @Override
    public Answer generate(GenerationRoute route, GenerationRequest request, Duration remaining, ModelLoading loading)
            throws InterruptedException {
        long deadline = Deadlines.in(remaining);
        Map<String, Object> body = chatOf(route, request, false, deadline);
        loading.await(loadOf(route));
        return read(post("/api/chat", body, until(deadline), engineBytes(route.maxOutputLength())), request.schema(),
                route.maxOutputLength());
    }

    /**
     * Calls the model of the route once and relays its output piece by piece. The checks that precede the call are those
     * of {@link #generate}: none of them follows a piece.
     */
    @Override
    public StreamEnd stream(GenerationRoute route, GenerationRequest request, Duration remaining, ModelLoading loading, FragmentSink sink)
            throws InterruptedException {
        long deadline = Deadlines.in(remaining);
        Map<String, Object> body = chatOf(route, request, true, deadline);
        loading.await(loadOf(route));
        try (EngineLines lines = http.postForLines("/api/chat", body, until(deadline), engineBytes(route.maxOutputLength()))) {
            return relay(lines, deadline, route.maxOutputLength(), sink);
        }
    }

    /**
     * Checks the engine and the runtime of the route, then builds the call of one request.
     *
     * @throws GatewayFailure UNAVAILABLE for a cloud that is not disabled, a model the engine does not hold, a runtime
     *         that is not the one of the profile or that contradicts the route, CONTEXT_LIMIT, BAD_RESPONSE or TIMEOUT
     */
    private Map<String, Object> chatOf(GenerationRoute route, GenerationRequest request, boolean stream, long deadline)
            throws InterruptedException {
        models.requireCloudDisabled(until(deadline));
        if (route.profile().isPresent()) {
            runtimes.require(route.profile().get(), deadline);
        }
        int carried = instructionBytesOf(route.model(), until(deadline));
        if (!route.acceptsRuntime(carried > 0)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        OptionalInt counted = route.profile().map(counts::tokens).orElse(OptionalInt.empty());
        requireRoom(route.room(request, carried, counted), route.profile());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", route.model());
        body.put("stream", stream);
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
        return body;
    }

    /**
     * Refuses a request without room, and has the engine count the instruction when only that count is missing (PRS-09).
     *
     * @throws GatewayFailure CONTEXT_LIMIT, or UNAVAILABLE for a request the count may let through later
     */
    private void requireRoom(InputBound.Room room, Optional<ModelProfile> called) {
        if (room == InputBound.Room.NEEDS_COUNT) {
            called.ifPresent(counts::request);
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        if (room == InputBound.Room.EXCEEDS) {
            throw new GatewayFailure(Code.CONTEXT_LIMIT);
        }
    }

    /**
     * Pushes the content of each line to the sink until the line that ends the output.
     *
     * @throws GatewayFailure UNAVAILABLE for an error the engine reports or an answer closed before its end, BAD_RESPONSE
     *         for an unreadable line, an output above {@code maxLength} code points, a blank output or an
     *         unknown stop reason, TIMEOUT at the deadline
     */
    private StreamEnd relay(EngineLines lines, long deadline, int maxLength, FragmentSink sink) throws InterruptedException {
        StrippedLength length = new StrippedLength();
        boolean blank = true;
        for (String line = lines.next(until(deadline)); line != null; line = lines.next(until(deadline))) {
            if (line.isBlank()) {
                continue;
            }
            JsonNode root = tree(line.getBytes(StandardCharsets.UTF_8));
            if (!root.isObject() || root.has("error")) {
                throw new GatewayFailure(root.has("error") ? Code.UNAVAILABLE : Code.BAD_RESPONSE);
            }
            String fragment = root.path("message").path("content").asText("");
            if (!fragment.isEmpty()) {
                if (length.add(fragment) > maxLength) {
                    throw new GatewayFailure(Code.BAD_RESPONSE);
                }
                blank = blank && Blank.matches(fragment);
                sink.accept(fragment);
            }
            if (root.path("done").asBoolean(false)) {
                return endOf(root.path("done_reason").asText(), blank);
            }
        }
        throw new GatewayFailure(Code.UNAVAILABLE);
    }

    /** @throws GatewayFailure BAD_RESPONSE for a normal stop after a blank output, and for any reason but a stop or the bound */
    private static StreamEnd endOf(String reason, boolean blank) {
        if ("length".equals(reason)) {
            return StreamEnd.TRUNCATED;
        }
        if (!"stop".equals(reason) || blank) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        return StreamEnd.COMPLETE;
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
    public boolean reachable(Duration remaining) {
        try {
            models.requireCloudDisabled(remaining);
            return true;
        } catch (GatewayFailure e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean ready(Duration remaining) {
        long deadline = Deadlines.in(remaining);
        try {
            inspectRuntime(deadline);
            return profile.acceptsRuntime(runtimeInstructionBytes > 0);
        } catch (GatewayFailure e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public ModelLoad modelLoad() {
        ModelLoad load = summaryLoad();
        return new ModelLoad() {

            @Override
            public boolean done(Duration remaining) throws InterruptedException {
                return load.done(remaining);
            }

            @Override
            public void run(Duration limit) throws InterruptedException {
                long deadline = Deadlines.in(limit);
                models.requireCloudDisabled(until(deadline));
                inspectRuntime(deadline);
                load.run(until(deadline));
            }
        };
    }

    private ModelLoad summaryLoad() {
        return loadOf(profile.model(), profile.sendsOptions(), profile.contextTokens());
    }

    private ModelLoad loadOf(GenerationRoute route) {
        return loadOf(route.model(), route.sendsOptions(), route.contextTokens());
    }

    /**
     * The context size must match the one of the requests, or the first of them would load the model again. A profile that
     * takes no options keeps the context of its runtime.
     */
    private ModelLoad loadOf(String model, boolean sendsOptions, int contextTokens) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        if (sendsOptions) {
            body.put("options", Map.of("num_ctx", contextTokens));
        }
        return new EngineLoad(http, models, model, sendsOptions ? contextTokens : 0, "/api/generate", body);
    }

    /**
     * Compares the runtime with the profile, then reads whether it carries an instruction. Its text is measured, never
     * kept nor logged. The length kept is the one of the qualified runtime: another one is refused before its description.
     */
    private void inspectRuntime(long deadline) throws InterruptedException {
        runtimes.require(profile, deadline);
        runtimeInstructionBytes = describedInstructionBytes(profile.model(), until(deadline));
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
     * @return UTF-8 length of the instruction the runtime carries, 0 when it carries none
     */
    private int requireMatchingRuntime() {
        int carried = runtimeInstructionBytes;
        if (carried == UNKNOWN || !profile.acceptsRuntime(carried > 0)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        return carried;
    }

    private static Map<String, Object> message(ChatMessage message) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("role", message.role());
        entry.put("content", message.content());
        return entry;
    }

    private byte[] get(String path, Duration remaining) throws InterruptedException {
        return http.get(path, remaining, MAX_ENGINE_BYTES);
    }

    private byte[] post(String path, Map<String, Object> body, Duration remaining) throws InterruptedException {
        return post(path, body, remaining, MAX_ENGINE_BYTES);
    }

    private byte[] post(String path, Map<String, Object> body, Duration remaining, int maxBytes) throws InterruptedException {
        return http.post(path, body, remaining, maxBytes);
    }

    /**
     * Bound in bytes of the engine answer that carries an output. It grows with the length of the output, so that an
     * output of one code point per line meets its length first. Lines that add no code point, such as those of a reasoning
     * or the blanks at the edges of the output, count in bytes only: enough of them reach this bound before the length, and
     * the answer is refused by the same BAD_RESPONSE.
     */
    static int engineBytes(int maxOutputLength) {
        long beyondCommon = Math.max(0, maxOutputLength - GenerationRoute.COMMON_OUTPUT_LENGTH);
        return (int) Math.min(Integer.MAX_VALUE, MAX_ENGINE_BYTES + LINE_BYTES * beyondCommon);
    }

    /** @param maxLength bound of the output without the blanks at its edges, in code points */
    private Answer read(byte[] body, OutputSchema schema, int maxLength) {
        JsonNode root = tree(body);
        String content = root.path("message").path("content").asText("").strip();
        boolean complete = root.path("done").asBoolean(false) && "stop".equals(root.path("done_reason").asText());
        if (!complete || Blank.matches(content) || content.codePointCount(0, content.length()) > maxLength) {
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

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
