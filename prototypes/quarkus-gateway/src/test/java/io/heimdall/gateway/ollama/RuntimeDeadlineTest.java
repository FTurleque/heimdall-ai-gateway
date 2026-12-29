package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.TestLoads;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.OutputCheck;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.SummaryPrompt;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The reads of the digest and of the version take their time from the caller (PID-02, PID-03). The engine answers the call
 * before a read slowly, then never answers the read: a read with a time of its own would end far after the caller.
 */
@Timeout(30)
class RuntimeDeadlineTest {

    private static final Duration ENOUGH = Duration.ofSeconds(10);
    private static final Duration TOTAL = Duration.ofMillis(1_000);
    /** Time the slow answer takes from the total. */
    private static final long SLOW_MS = 600;
    /** Below {@link #SLOW_MS} plus {@link #TOTAL}, the end of a read that would get the whole time again. */
    private static final long LATEST_MS = 1_450;
    private static final ModelProfile PROFILE =
            TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, "0.31.2");
    private static final GenerationRoute ROUTE = GenerationRoute.of(PROFILE, ENOUGH, OutputCheck.COMMON_OUTPUT_LENGTH);
    private static final GenerationRequest REQUEST = new GenerationRequest("essai", null, "Texte synthétique.", null);

    private static final Map<String, String> ANSWERS = Map.of(
            "/api/status", "{\"cloud\":{\"disabled\":true}}",
            "/api/tags", "{\"models\":[{\"name\":\"essai:0.1.0\",\"digest\":\"" + TestProfiles.DIGEST + "\"}]}",
            "/api/version", "{\"version\":\"0.32.0\"}",
            "/api/show", "{\"system\":\"Instruction synthétique.\"}",
            "/api/ps", "{\"models\":[{\"name\":\"essai:0.1.0\"}]}",
            "/api/generate", "{\"done\":true}",
            "/api/chat", "{\"message\":{\"content\":\"Sortie.\"},\"done\":true,\"done_reason\":\"stop\"}");

    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final CountDownLatch over = new CountDownLatch(1);
    private final Set<String> slow = ConcurrentHashMap.newKeySet();
    private final Set<String> silent = ConcurrentHashMap.newKeySet();
    private final List<String> received = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private OllamaAdapter adapter;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(threads);
        server.createContext("/", this::answer);
        server.start();
        adapter = new OllamaAdapter(new OllamaAdapter.Settings(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                Set.of(), PROFILE, Optional.empty(), new SummaryPrompt("<article>{text}</article>"), 42, ENOUGH), new ObjectMapper(), TestProfiles.NO_COUNTS);
        adapter.modelLoad().run(ENOUGH);
        assertTrue(adapter.ready(ENOUGH), "control");
        for (String operation : List.of("summary", "generation", "stream")) {
            call(operation, ENOUGH);
        }
        assertEquals(3, received.stream().filter("/api/chat"::equals).count(), "control");
        received.clear();
    }

    @AfterEach
    void stop() {
        over.countDown();
        server.stop(0);
        threads.close();
    }

    @ParameterizedTest
    @CsvSource({
        "summary,/api/status,/api/tags", "summary,/api/tags,/api/version",
        "generation,/api/status,/api/tags", "generation,/api/tags,/api/version",
        "stream,/api/status,/api/tags", "stream,/api/tags,/api/version"})
    void endsTheRequestAtItsDeadlineWithoutInference(String operation, String slowPath, String silentPath) {
        slow.add(slowPath);
        silent.add(silentPath);
        long start = System.nanoTime();
        assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> call(operation, TOTAL)).code());
        assertEndedInTime(start, silentPath);
        assertFalse(received.contains("/api/chat"), received.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/tags", "/api/version"})
    void isNotReadyOnceTheTimeOfTheProbeHasPassed(String silentPath) {
        if (!"/api/tags".equals(silentPath)) {
            slow.add("/api/tags");
        }
        silent.add(silentPath);
        long start = System.nanoTime();
        assertFalse(adapter.ready(TOTAL));
        assertEndedInTime(start, silentPath);
    }

    private void assertEndedInTime(long start, String silentPath) {
        long elapsed = Duration.ofNanos(System.nanoTime() - start).toMillis();
        assertTrue(elapsed < LATEST_MS, "ended after " + elapsed + " ms");
        assertEquals(silentPath, received.getLast(), "nothing follows the read the engine leaves without an answer");
    }

    private void call(String operation, Duration remaining) throws InterruptedException {
        switch (operation) {
            case "summary" -> adapter.summarize("Texte synthétique.", null, remaining, TestLoads.NONE);
            case "generation" -> adapter.generate(ROUTE, REQUEST, remaining, TestLoads.NONE);
            default -> adapter.stream(ROUTE, REQUEST, remaining, TestLoads.NONE, fragment -> { });
        }
    }

    private void answer(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        exchange.getRequestBody().readAllBytes();
        received.add(path);
        try {
            if (silent.contains(path)) {
                over.await();
            } else if (slow.contains(path)) {
                over.await(SLOW_MS, TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] body = ANSWERS.get(path).getBytes(StandardCharsets.UTF_8);
        try (exchange) {
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }
}
