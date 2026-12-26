package io.heimdall.gateway.ollama;

import static io.heimdall.gateway.ollama.Deadlines.until;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InstructionProbe;
import io.heimdall.gateway.domain.ModelProfile;
import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Reads the token count that Ollama reports for a fixed text, sent to the runtime of a profile as a request would be. */
public final class OllamaInstructionProbe implements InstructionProbe {

    /**
     * Route to the engine.
     *
     * @param allowedHosts engine hosts accepted besides loopback
     * @param keepAlive time the engine keeps the model after a call
     */
    public record Settings(URI engine, Set<String> allowedHosts, Duration keepAlive) {

        public Settings {
            allowedHosts = Set.copyOf(allowedHosts);
        }
    }

    /** Synthetic text of a measure. */
    public static final String TEXT = "Ok";

    /** Bound of the answer: its output is bounded by the parameters of the runtime only. */
    private static final int MAX_BYTES = 1 << 20;

    private final Settings settings;
    private final EngineHttp http;
    private final EngineModels models;
    private final RuntimeCheck runtimes;

    public OllamaInstructionProbe(Settings settings, ObjectMapper json) {
        this.settings = settings;
        this.http = new EngineHttp(settings.engine(), json);
        this.models = new EngineModels(http);
        this.runtimes = new RuntimeCheck(models);
    }

    @Override
    public int count(ModelProfile profile, Duration remaining) throws InterruptedException {
        EngineAddress.check(settings.engine(), profile.model(), settings.allowedHosts());
        long deadline = Deadlines.in(remaining);
        models.requireCloudDisabled(until(deadline));
        runtimes.require(profile, deadline);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", profile.model());
        body.put("stream", false);
        body.put("keep_alive", settings.keepAlive().toSeconds());
        // By default the engine shortens an instruction longer than the context without a word, and counts what is left.
        body.put("truncate", false);
        body.put("messages", List.of(Map.of("role", ChatMessage.USER, "content", TEXT)));
        int tokens = tokensOf(http.postForReply("/api/chat", body, until(deadline), MAX_BYTES));
        runtimes.require(profile, deadline);
        return tokens;
    }

    /** The output itself is ignored, even when the engine cut it. */
    private int tokensOf(EngineHttp.Reply reply) {
        if (reply.status() != 200) {
            throw new GatewayFailure(overflow(reply) ? Code.CONTEXT_LIMIT : Code.UNAVAILABLE);
        }
        JsonNode root = http.tree(reply.body());
        JsonNode count = root.path("prompt_eval_count");
        if (!root.path("done").asBoolean(false) || !count.canConvertToInt() || !count.isIntegralNumber() || count.intValue() <= 0) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        return count.intValue();
    }

    /** Recognises the refusal of a request above the context; the answer is read, never kept. */
    private boolean overflow(EngineHttp.Reply reply) {
        try {
            String message = http.tree(reply.body()).path("error").asText("").toLowerCase(Locale.ROOT);
            return reply.status() == 400 && message.contains("exceed") && message.contains("context");
        } catch (GatewayFailure unreadable) {
            return false;
        }
    }
}
