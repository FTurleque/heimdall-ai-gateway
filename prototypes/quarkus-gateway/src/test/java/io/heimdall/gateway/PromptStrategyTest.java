package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.SummaryFailure;
import io.heimdall.gateway.ollama.OllamaAdapter;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** PRS-02 to PRS-04 and PRS-07: which instruction and which options reach the engine, read from the body it receives. */
@Timeout(10)
class PromptStrategyTest {

    private static final String INSTRUCTION = "Instruction synthétique de l'opération.";
    private static final String EMBEDDED_INSTRUCTION = "Instruction synthétique intégrée au runtime.";
    private static final ModelProfile EMBEDDED =
            new ModelProfile("essai-embedded", "0.1.0", "essai-embedded:0.1.0", PromptStrategy.EMBEDDED, 4096, 256);
    private static final ModelProfile BASE = ModelProfile.base("local:7b", 8192, 400);
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Engine whose state belongs to this test only, apart from the one of the Quarkus tests. */
    private HttpServer server;
    private final AtomicReference<String> show = new AtomicReference<>("{}");
    private final AtomicReference<String> chat = new AtomicReference<>();
    private final AtomicReference<String> load = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/status", exchange -> answer(exchange, FakeEngine.CLOUD_DISABLED));
        server.createContext("/api/ps", exchange -> answer(exchange,
                "{\"models\":[{\"name\":\"local:7b\"},{\"name\":\"essai-embedded:0.1.0\"}]}"));
        server.createContext("/api/show", exchange -> answer(exchange, show.get()));
        server.createContext("/api/generate", exchange -> {
            load.set(read(exchange));
            answer(exchange, "{\"done\":true,\"done_reason\":\"load\"}");
        });
        server.createContext("/api/chat", exchange -> {
            calls.incrementAndGet();
            chat.set(read(exchange));
            answer(exchange, FakeEngine.COMPLETE);
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private OllamaAdapter adapter(ModelProfile profile, String instruction) {
        return new OllamaAdapter(new OllamaAdapter.Settings(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                Set.of(), profile, Optional.ofNullable(instruction), "<article>{text}</article>", 42, Duration.ofMinutes(5),
                Duration.ofMinutes(5)), JSON);
    }

    /** Loads as the model keeper does, then summarises. */
    private JsonNode summarize(OllamaAdapter adapter, String text) throws Exception {
        adapter.load();
        adapter.summarize(text, null, Duration.ofSeconds(5));
        return JSON.readTree(chat.get());
    }

    @Test
    void anEmbeddedProfileReceivesNoInstructionNorOption() throws Exception {
        show.set("{\"system\":\"" + EMBEDDED_INSTRUCTION + "\",\"template\":\"{{ .Prompt }}\"}");
        JsonNode body = summarize(adapter(EMBEDDED, null), "Un texte synthétique.");
        assertEquals("essai-embedded:0.1.0", body.path("model").asText());
        assertEquals(1, body.path("messages").size());
        body.path("messages").forEach(message -> assertEquals("user", message.path("role").asText()));
        for (String field : new String[] {"system", "template", "options"}) {
            assertFalse(body.has(field), field);
        }
        assertFalse(chat.get().contains(INSTRUCTION));
        assertFalse(JSON.readTree(load.get()).has("options"), "the load keeps the parameters of the runtime");
    }

    @Test
    void anEmbeddedProfileRefusesATextBeyondItsContextWithoutInference() throws Exception {
        show.set("{\"system\":\"" + EMBEDDED_INSTRUCTION + "\"}");
        OllamaAdapter adapter = adapter(EMBEDDED, null);
        adapter.load();
        // Fits the 8192 tokens of the base model, not the 4096 of the profile less its 256 reserved for the answer.
        String text = "a".repeat(3_900);
        SummaryFailure refusal = assertThrows(SummaryFailure.class, () -> adapter.summarize(text, null, Duration.ofSeconds(5)));
        assertEquals(SummaryFailure.Code.CONTEXT_LIMIT, refusal.code());
        assertEquals(0, calls.get());
        show.set("{}");
        OllamaAdapter base = adapter(BASE, INSTRUCTION);
        base.load();
        assertDoesNotThrow(() -> base.summarize(text, null, Duration.ofSeconds(5)), "control");
    }

    @Test
    void anEmbeddedProfileCountsItsOwnInstructionInTheBound() throws Exception {
        show.set("{\"system\":\"" + "b".repeat(3_700) + "\"}");
        OllamaAdapter adapter = adapter(EMBEDDED, null);
        adapter.load();
        SummaryFailure refusal = assertThrows(SummaryFailure.class,
                () -> adapter.summarize("a".repeat(100), null, Duration.ofSeconds(5)));
        assertEquals(SummaryFailure.Code.CONTEXT_LIMIT, refusal.code());
        assertEquals(0, calls.get());
    }

    @Test
    void anEmbeddedRuntimeWithoutInstructionIsNotReady() throws Exception {
        OllamaAdapter adapter = adapter(EMBEDDED, null);
        adapter.load();
        assertFalse(adapter.ready());
        assertEquals(SummaryFailure.Code.UNAVAILABLE,
                assertThrows(SummaryFailure.class, () -> adapter.summarize("a", null, Duration.ofSeconds(5))).code());
        assertEquals(0, calls.get());
    }

    @Test
    void aBaseModelReceivesTheInstructionOnceWithItsOptions() throws Exception {
        JsonNode body = summarize(adapter(BASE, INSTRUCTION), "Un texte synthétique.");
        JsonNode messages = body.path("messages");
        assertEquals(2, messages.size());
        assertEquals("system", messages.get(0).path("role").asText());
        assertEquals(INSTRUCTION, messages.get(0).path("content").asText());
        assertEquals("user", messages.get(1).path("role").asText());
        assertEquals(8192, body.path("options").path("num_ctx").asInt());
        assertEquals(400, body.path("options").path("num_predict").asInt());
        assertTrue(adapter(BASE, INSTRUCTION).ready());
    }

    @Test
    void anInjectedModelWhoseRuntimeCarriesAnInstructionIsNotReady() throws Exception {
        show.set("{\"system\":\"" + EMBEDDED_INSTRUCTION + "\"}");
        OllamaAdapter adapter = adapter(BASE, INSTRUCTION);
        adapter.load();
        assertFalse(adapter.ready());
        assertEquals(SummaryFailure.Code.UNAVAILABLE,
                assertThrows(SummaryFailure.class, () -> adapter.summarize("a", null, Duration.ofSeconds(5))).code());
        assertEquals(0, calls.get());
        show.set("{\"system\":\"\"}");
        assertTrue(adapter.ready(), "an empty instruction is no instruction");
        assertDoesNotThrow(() -> adapter.summarize("a", null, Duration.ofSeconds(5)));
    }

    @Test
    void noInferenceBeforeTheRuntimeHasBeenInspected() {
        assertEquals(SummaryFailure.Code.UNAVAILABLE, assertThrows(SummaryFailure.class,
                () -> adapter(BASE, INSTRUCTION).summarize("a", null, Duration.ofSeconds(5))).code());
        assertEquals(0, calls.get());
    }

    @Test
    void anUnreadableDescriptionOfTheRuntimeKeepsTheServiceNotReady() throws Exception {
        show.set("[]");
        OllamaAdapter adapter = adapter(BASE, INSTRUCTION);
        assertThrows(SummaryFailure.class, adapter::load);
        assertFalse(adapter.ready());
        show.set("{\"system\":42}");
        assertFalse(adapter.ready());
    }

    @Test
    void refusesToPairAnInstructionWithAnEmbeddedProfile() {
        IllegalStateException refusal = assertThrows(IllegalStateException.class,
                () -> EMBEDDED.requireInstructionOwner("summary", true));
        assertEquals("Operation summary sets an instruction for the EMBEDDED profile essai-embedded", refusal.getMessage());
        assertEquals("Operation summary lacks an instruction for the INJECTED profile local:7b",
                assertThrows(IllegalStateException.class, () -> BASE.requireInstructionOwner("summary", false)).getMessage());
        assertDoesNotThrow(() -> EMBEDDED.requireInstructionOwner("summary", false));
        assertDoesNotThrow(() -> BASE.requireInstructionOwner("summary", true));
        IllegalStateException adapterRefusal = assertThrows(IllegalStateException.class, () -> adapter(EMBEDDED, INSTRUCTION));
        assertFalse(adapterRefusal.getMessage().contains(INSTRUCTION));
        assertThrows(IllegalStateException.class, () -> adapter(BASE, null));
    }

    @Test
    void aProfileNeedsCompleteBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> new ModelProfile("p", "1", "m", PromptStrategy.EMBEDDED, 512, 512));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile("p", "1", "m", null, 512, 10));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile(" ", "1", "m", PromptStrategy.INJECTED, 512, 10));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile("p", "1", "m", PromptStrategy.INJECTED, 512, 0));
    }

    private static String read(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void answer(HttpExchange exchange, String content) throws IOException {
        byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
