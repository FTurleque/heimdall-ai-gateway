package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.domain.SummaryPrompt;
import io.heimdall.gateway.ollama.OllamaAdapter;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What reaches the engine, read from the calls it receives: the instruction and the options (PRS-02 to PRS-04 and
 * PRS-07), and nothing for a caller who already left.
 */
@Timeout(10)
class PromptStrategyTest {

    private static final String INSTRUCTION = "Instruction synthétique de l'opération.";
    private static final String EMBEDDED_INSTRUCTION = "Instruction synthétique intégrée au runtime.";
    private static final ModelProfile EMBEDDED =
            TestProfiles.published("essai-embedded", "essai-embedded:0.1.0", PromptStrategy.EMBEDDED, 4096, 256, "0.31.2");
    private static final ModelProfile BASE = ModelProfile.base("local:7b", 8192, 400);
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Engine whose state belongs to this test only, apart from the one of the Quarkus tests. */
    private HttpServer server;
    private final AtomicReference<String> show = new AtomicReference<>("{}");
    private final AtomicReference<String> digest = new AtomicReference<>(TestProfiles.DIGEST);
    private final AtomicReference<String> version = new AtomicReference<>("0.32.0");
    private final AtomicReference<String> chat = new AtomicReference<>();
    private final AtomicReference<String> load = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/status", exchange -> answer(exchange, FakeEngine.CLOUD_DISABLED));
        server.createContext("/api/tags", exchange -> answer(exchange,
                "{\"models\":[{\"name\":\"essai-embedded:0.1.0\",\"digest\":\"" + digest.get() + "\"}]}"));
        server.createContext("/api/version", exchange -> answer(exchange, "{\"version\":\"" + version.get() + "\"}"));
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
        return adapter(profile, instruction, JSON);
    }

    private OllamaAdapter adapter(ModelProfile profile, String instruction, ObjectMapper json) {
        return new OllamaAdapter(new OllamaAdapter.Settings(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                Set.of(), profile, Optional.ofNullable(instruction), new SummaryPrompt("<article>{text}</article>"), 42, Duration.ofMinutes(5)), json, TestProfiles.NO_COUNTS);
    }

    /** Loads as the model keeper does, then summarises. */
    private JsonNode summarize(OllamaAdapter adapter, String text) throws Exception {
        adapter.modelLoad().run(Duration.ofSeconds(5));
        adapter.summarize(text, null, Duration.ofSeconds(5), TestLoads.NONE);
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
        adapter.modelLoad().run(Duration.ofSeconds(5));
        // Fits the 8192 tokens of the base model, not the 4096 of the profile less its 256 reserved for the answer.
        String text = "a".repeat(3_900);
        GatewayFailure refusal = assertThrows(GatewayFailure.class, () -> adapter.summarize(text, null, Duration.ofSeconds(5), TestLoads.NONE));
        assertEquals(GatewayFailure.Code.CONTEXT_LIMIT, refusal.code());
        assertEquals(0, calls.get());
        show.set("{}");
        OllamaAdapter base = adapter(BASE, INSTRUCTION);
        base.modelLoad().run(Duration.ofSeconds(5));
        assertDoesNotThrow(() -> base.summarize(text, null, Duration.ofSeconds(5), TestLoads.NONE), "control");
    }

    @Test
    void anEmbeddedProfileCountsItsOwnInstructionInTheBound() throws Exception {
        show.set("{\"system\":\"" + "b".repeat(3_700) + "\"}");
        OllamaAdapter adapter = adapter(EMBEDDED, null);
        adapter.modelLoad().run(Duration.ofSeconds(5));
        GatewayFailure refusal = assertThrows(GatewayFailure.class,
                () -> adapter.summarize("a".repeat(100), null, Duration.ofSeconds(5), TestLoads.NONE));
        assertEquals(GatewayFailure.Code.UNAVAILABLE, refusal.code(), "the count of the engine could let it through");
        assertEquals(0, calls.get());
    }

    @Test
    void anEmbeddedRuntimeWithoutInstructionIsNotReady() throws Exception {
        OllamaAdapter adapter = adapter(EMBEDDED, null);
        adapter.modelLoad().run(Duration.ofSeconds(5));
        assertFalse(adapter.ready(Duration.ofSeconds(1)));
        assertEquals(GatewayFailure.Code.UNAVAILABLE,
                assertThrows(GatewayFailure.class, () -> adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE)).code());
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
        assertTrue(adapter(BASE, INSTRUCTION).ready(Duration.ofSeconds(1)));
    }

    @Test
    void anInjectedModelWhoseRuntimeCarriesAnInstructionIsNotReady() throws Exception {
        show.set("{\"system\":\"" + EMBEDDED_INSTRUCTION + "\"}");
        OllamaAdapter adapter = adapter(BASE, INSTRUCTION);
        adapter.modelLoad().run(Duration.ofSeconds(5));
        assertFalse(adapter.ready(Duration.ofSeconds(1)));
        assertEquals(GatewayFailure.Code.UNAVAILABLE,
                assertThrows(GatewayFailure.class, () -> adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE)).code());
        assertEquals(0, calls.get());
        show.set("{\"system\":\"\"}");
        assertTrue(adapter.ready(Duration.ofSeconds(1)), "an empty instruction is no instruction");
        assertDoesNotThrow(() -> adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE));
    }

    @Test
    void noInferenceBeforeTheRuntimeHasBeenInspected() {
        assertEquals(GatewayFailure.Code.UNAVAILABLE, assertThrows(GatewayFailure.class,
                () -> adapter(BASE, INSTRUCTION).summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE)).code());
        assertEquals(0, calls.get());
    }

    /** The caller leaves after the check of the engine and before the inference: the body is written between the two. */
    @Test
    void sendsNoInferenceForACallerWhoAlreadyLeft() throws Exception {
        ObjectMapper leaving = new ObjectMapper() {
            @Override
            public byte[] writeValueAsBytes(Object value) throws JsonProcessingException {
                if (value instanceof Map<?, ?> body && body.containsKey("messages")) {
                    Thread.currentThread().interrupt();
                }
                return super.writeValueAsBytes(value);
            }
        };
        OllamaAdapter adapter = adapter(BASE, INSTRUCTION, leaving);
        adapter.modelLoad().run(Duration.ofSeconds(5));
        SentCalls sent = SentCalls.observe(adapter);
        assertThrows(InterruptedException.class, () -> adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE));
        assertEquals(List.of("/api/status"), sent.paths);
        assertFalse(Thread.currentThread().isInterrupted(), "the exception carries the interruption");
    }

    /** PID-02-S4 and PID-03-S2: the runtime is compared at each request, not only when the keeper loads it. */
    @Test
    void comparesTheRuntimeOfAProfileBeforeEachSummary() throws Exception {
        show.set("{\"system\":\"" + EMBEDDED_INSTRUCTION + "\"}");
        OllamaAdapter adapter = adapter(EMBEDDED, null);
        summarize(adapter, "Un texte synthétique.");
        assertTrue(adapter.ready(Duration.ofSeconds(1)));
        load.set(null);
        digest.set(FakeEngine.OTHER_DIGEST);
        assertRefusedWithoutInference(adapter);
        digest.set(TestProfiles.DIGEST);
        version.set("0.31.1");
        assertRefusedWithoutInference(adapter);
        version.set("0.31.2");
        assertTrue(adapter.ready(Duration.ofSeconds(1)), "restored without a restart");
        assertDoesNotThrow(() -> adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE));
    }

    private void assertRefusedWithoutInference(OllamaAdapter adapter) {
        int before = calls.get();
        assertEquals(GatewayFailure.Code.UNAVAILABLE,
                assertThrows(GatewayFailure.class, () -> adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE)).code());
        assertFalse(adapter.ready(Duration.ofSeconds(1)));
        assertThrows(GatewayFailure.class, () -> adapter.modelLoad().run(Duration.ofSeconds(5)));
        assertEquals(before, calls.get());
        assertEquals(null, load.get(), "a refused runtime is not loaded either");
    }

    /** The version costs a call only when the manifest declares a minimum, and a base model costs none. */
    @Test
    void readsOnlyWhatTheProfileDeclares() throws Exception {
        show.set("{\"system\":\"" + EMBEDDED_INSTRUCTION + "\"}");
        assertEquals(List.of("/api/status", "/api/tags", "/api/version", "/api/chat"), pathsOfASummary(EMBEDDED, null));
        assertEquals(List.of("/api/status", "/api/tags", "/api/chat"),
                pathsOfASummary(TestProfiles.embedded("essai-embedded", "essai-embedded:0.1.0", 4096, 256), null));
        show.set("{}");
        assertEquals(List.of("/api/status", "/api/chat"), pathsOfASummary(BASE, INSTRUCTION));
    }

    private List<String> pathsOfASummary(ModelProfile profile, String instruction) throws Exception {
        OllamaAdapter adapter = adapter(profile, instruction);
        adapter.modelLoad().run(Duration.ofSeconds(5));
        SentCalls sent = SentCalls.observe(adapter);
        adapter.summarize("a", null, Duration.ofSeconds(5), TestLoads.NONE);
        return sent.paths;
    }

    @Test
    void anUnreadableDescriptionOfTheRuntimeKeepsTheServiceNotReady() throws Exception {
        show.set("[]");
        OllamaAdapter adapter = adapter(BASE, INSTRUCTION);
        assertThrows(GatewayFailure.class, () -> adapter.modelLoad().run(Duration.ofSeconds(5)));
        assertFalse(adapter.ready(Duration.ofSeconds(1)));
        show.set("{\"system\":42}");
        assertFalse(adapter.ready(Duration.ofSeconds(1)));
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
                () -> new ModelProfile("p", "1", "m", new RuntimeRule(PromptStrategy.EMBEDDED, 512, 512), Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile("p", "1", "m", new RuntimeRule(null, 512, 10), Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile("p", "1", "m", null, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile(" ", "1", "m", new RuntimeRule(PromptStrategy.INJECTED, 512, 10), Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new ModelProfile("p", "1", "m", new RuntimeRule(PromptStrategy.INJECTED, 512, 0), Optional.empty()));
    }

    /**
     * Records the calls handed to the HTTP client. A call sent then aborted at once reaches the server only some of the
     * time: the server cannot tell that nothing was sent.
     */
    private static final class SentCalls extends HttpClient {

        private final List<String> paths = new CopyOnWriteArrayList<>();
        private final HttpClient client;

        private SentCalls(HttpClient client) {
            this.client = client;
        }

        /** Takes the place of the client of the adapter, which has no other access for a test. */
        static SentCalls observe(OllamaAdapter adapter) throws ReflectiveOperationException {
            Field http = OllamaAdapter.class.getDeclaredField("http");
            http.setAccessible(true);
            Object engine = http.get(adapter);
            Field client = engine.getClass().getDeclaredField("client");
            client.setAccessible(true);
            SentCalls sent = new SentCalls((HttpClient) client.get(engine));
            client.set(engine, sent);
            return sent;
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
            paths.add(request.uri().getPath());
            return client.sendAsync(request, handler);
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler,
                HttpResponse.PushPromiseHandler<T> pushes) {
            paths.add(request.uri().getPath());
            return client.sendAsync(request, handler, pushes);
        }

        @Override
        public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler)
                throws IOException, InterruptedException {
            paths.add(request.uri().getPath());
            return client.send(request, handler);
        }

        @Override
        public Optional<CookieHandler> cookieHandler() {
            return client.cookieHandler();
        }

        @Override
        public Optional<Duration> connectTimeout() {
            return client.connectTimeout();
        }

        @Override
        public Redirect followRedirects() {
            return client.followRedirects();
        }

        @Override
        public Optional<ProxySelector> proxy() {
            return client.proxy();
        }

        @Override
        public SSLContext sslContext() {
            return client.sslContext();
        }

        @Override
        public SSLParameters sslParameters() {
            return client.sslParameters();
        }

        @Override
        public Optional<Authenticator> authenticator() {
            return client.authenticator();
        }

        @Override
        public Version version() {
            return client.version();
        }

        @Override
        public Optional<Executor> executor() {
            return client.executor();
        }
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
