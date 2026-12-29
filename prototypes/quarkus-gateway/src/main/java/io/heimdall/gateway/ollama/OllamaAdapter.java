package io.heimdall.gateway.ollama;

import static io.heimdall.gateway.ollama.Deadlines.until;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.Answer;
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
import io.heimdall.gateway.domain.OutputCheck;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.domain.StreamEnd;
import io.heimdall.gateway.domain.SummaryPrompt;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/** Calls the Ollama API, for a whole answer or one read line by line. Never follows redirects, uses a proxy or retries. */
public final class OllamaAdapter implements InferencePort, GenerationPort {

    /**
     * Engine every operation calls, and what the summary sends it. A generation brings its own route.
     *
     * @param allowedHosts engine hosts accepted besides loopback
     * @param profile model of the summary, with the owner of its instruction and its bounds
     * @param instruction system message of the summary, present only for an INJECTED model
     * @param prompt user message of the summary
     * @param seed seed any operation sends with the options of an INJECTED model
     * @param keepAlive time the engine keeps a model after a call
     */
    public record Settings(URI engine, Set<String> allowedHosts, ModelProfile profile, Optional<String> instruction,
            SummaryPrompt prompt, int seed, Duration keepAlive) {

        public Settings {
            allowedHosts = Set.copyOf(allowedHosts);
        }
    }

    /** The runtime has not been described by the engine yet. */
    private static final int UNKNOWN = -1;

    /** Bound of an engine answer in bytes, for an output up to {@link OutputCheck#COMMON_OUTPUT_LENGTH}. */
    private static final int MAX_ENGINE_BYTES = 1 << 20;
    /** Bytes of a streamed line that carries one code point, with room for a long model name. */
    private static final int LINE_BYTES = 256;
    private static final Duration CONNECT_TIMEOUT = EngineHttp.CONNECT_TIMEOUT;

    private final Settings settings;
    private final ModelProfile profile;
    private final ChatBody chat;
    private final ObjectMapper json;
    private final EngineHttp http;
    private final EngineModels models;
    private final RuntimeCheck runtimes;
    private final InstructionCounts counts;
    /** UTF-8 length of the instruction the runtime of the summary carries, read at load and readiness time only (design D3). */
    private volatile int runtimeInstructionBytes = UNKNOWN;

    public OllamaAdapter(Settings settings, ObjectMapper json, InstructionCounts counts) {
        EngineAddress.check(settings.engine(), settings.profile().model(), settings.allowedHosts());
        settings.profile().requireInstructionOwner(Operations.SUMMARY, settings.instruction().isPresent());
        this.settings = settings;
        this.profile = settings.profile();
        this.chat = new ChatBody(settings.keepAlive(), settings.seed());
        this.json = json;
        this.http = new EngineHttp(settings.engine(), json);
        this.models = new EngineModels(http);
        this.runtimes = new RuntimeCheck(models);
        this.counts = counts;
    }

    @Override
    public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) throws InterruptedException {
        long deadline = Deadlines.in(remaining);
        String message = settings.prompt().message(text);
        int carried = requireMatchingRuntime();
        int sent = utf8Length(message) + settings.instruction().map(OllamaAdapter::utf8Length).orElse(0);
        requireRoom(new InputBound(profile.runtime().contextTokens(), profile.runtime().outputTokens())
                .decide(sent, 1, carried, counts.tokens(profile)), Optional.of(profile));
        Map<String, Object> body = chat.of(profile.model(), profile.runtime(),
                profile.messages(settings.instruction().orElse(null), message), schema, false);
        models.requireCloudDisabled(until(deadline));
        runtimes.require(profile, deadline);
        loading.await(summaryLoad());
        return read(post("/api/chat", body, until(deadline)), schema, OutputCheck.COMMON_OUTPUT_LENGTH);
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
        loading.await(loadOf(route.model(), route.runtime()));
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
        loading.await(loadOf(route.model(), route.runtime()));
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
        if (!route.runtime().acceptsRuntime(carried > 0)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        OptionalInt counted = route.profile().map(counts::tokens).orElse(OptionalInt.empty());
        requireRoom(route.room(request, carried, counted), route.profile());
        return chat.of(route.model(), route.runtime(), route.messages(request), request.schema(), stream);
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
        OutputCheck output = new OutputCheck(maxLength);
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
                output.add(fragment);
                sink.accept(fragment);
            }
            if (root.path("done").asBoolean(false)) {
                return endOf(root.path("done_reason").asText(), output);
            }
        }
        throw new GatewayFailure(Code.UNAVAILABLE);
    }

    /** @throws GatewayFailure BAD_RESPONSE for a normal stop after a blank output, and for any reason but a stop or the bound */
    private static StreamEnd endOf(String reason, OutputCheck output) {
        if ("length".equals(reason)) {
            return StreamEnd.TRUNCATED;
        }
        if (!"stop".equals(reason)) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        output.requireContent();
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
            return profile.runtime().acceptsRuntime(runtimeInstructionBytes > 0);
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
        return loadOf(profile.model(), profile.runtime());
    }

    /**
     * The context size must match the one of the requests, or the first of them would load the model again. A profile that
     * takes no options keeps the context of its runtime.
     */
    private ModelLoad loadOf(String model, RuntimeRule runtime) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        if (runtime.sendsOptions()) {
            body.put("options", Map.of("num_ctx", runtime.contextTokens()));
        }
        return new EngineLoad(http, models, model, runtime.sendsOptions() ? runtime.contextTokens() : 0, "/api/generate", body);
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
        if (carried == UNKNOWN || !profile.runtime().acceptsRuntime(carried > 0)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        return carried;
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
        long beyondCommon = Math.max(0, maxOutputLength - OutputCheck.COMMON_OUTPUT_LENGTH);
        return (int) Math.min(Integer.MAX_VALUE, MAX_ENGINE_BYTES + LINE_BYTES * beyondCommon);
    }

    /** @param maxLength bound of the output without the blanks at its edges, in code points */
    private Answer read(byte[] body, OutputSchema schema, int maxLength) {
        JsonNode root = tree(body);
        String content = root.path("message").path("content").asText("").strip();
        if (!root.path("done").asBoolean(false) || !"stop".equals(root.path("done_reason").asText())) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        OutputCheck output = new OutputCheck(maxLength);
        output.add(content);
        output.requireContent();
        if (schema == null) {
            return new Answer.Text(content);
        }
        JsonNode object = tree(content.getBytes(StandardCharsets.UTF_8));
        if (!object.isObject()) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        Map<?, ?> decoded = json.convertValue(object, Map.class);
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
