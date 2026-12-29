package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.TestLoads;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.application.InstructionMeter;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InstructionCounts;
import io.heimdall.gateway.domain.ModelProfile;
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
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What a measure sends to the engine and what it accepts from it (PRS-08). */
@Timeout(20)
class OllamaInstructionProbeTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final String OTHER_DIGEST = "1".repeat(64);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ModelProfile PROFILE = TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null);

    /** Answers by path; a test replaces one of them. */
    private final Map<String, String> answers = new ConcurrentHashMap<>(Map.of(
            "/api/status", "{\"cloud\":{\"disabled\":true}}",
            "/api/show", "{\"system\":\"" + "i".repeat(5_000) + "\"}",
            "/api/ps", "{\"models\":[{\"name\":\"essai:0.1.0\"}]}",
            "/api/generate", "{\"done\":true}",
            "/api/chat", counted("1234")));
    private final List<String> chats = new CopyOnWriteArrayList<>();
    private volatile String digest = TestProfiles.DIGEST;
    /** Digest the engine lists once it answered a measure. */
    private volatile String nextDigest = TestProfiles.DIGEST;
    private volatile int status = 200;
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String answer = answers.get(path);
            if ("/api/tags".equals(path)) {
                answer = "{\"models\":[{\"name\":\"essai:0.1.0\",\"digest\":\"" + digest + "\"}]}";
            } else if ("/api/chat".equals(path)) {
                chats.add(request);
                digest = nextDigest;
            }
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.sendResponseHeaders("/api/chat".equals(path) ? status : 200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void PRS_08_S3_sendsAFixedTextWithoutInstructionNorOptionAndRefusesTruncation() throws Exception {
        assertEquals(1_234, probe().count(PROFILE, ENOUGH));
        assertEquals(1, chats.size());
        JsonNode body = JSON.readTree(chats.getFirst());
        assertEquals(JSON.readTree("{\"model\":\"essai:0.1.0\",\"stream\":false,\"keep_alive\":300,\"truncate\":false,"
                + "\"messages\":[{\"role\":\"user\",\"content\":\"Ok\"}]}"), body);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "null", "\"1234\"", "12.5", "99999999999", "true"})
    void PRS_09_S3_refusesAnUnreadableCount(String count) {
        answers.put("/api/chat", counted(count));
        assertEquals(Code.BAD_RESPONSE, refusal());
    }

    @Test
    void PRS_09_S3_refusesAnAnswerWithoutACountOrWithoutItsEnd() {
        for (String answer : List.of("{\"done\":true}", "{\"prompt_eval_count\":12}", "[]", "?")) {
            answers.put("/api/chat", answer);
            assertEquals(Code.BAD_RESPONSE, refusal(), answer);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "400 | request (4011 tokens) exceeds the available context size (2048 tokens), try increasing it | CONTEXT_LIMIT",
        "400 | the input length exceeds the context length | CONTEXT_LIMIT",
        "400 | the request exceeds a limit | UNAVAILABLE",
        "400 | unknown context | UNAVAILABLE",
        "500 | exceeds the available context size | UNAVAILABLE"})
    void PRS_08_S5_namesAnInstructionLongerThanTheContext(int code, String error, Code expected) {
        status = code;
        answers.put("/api/chat", "{\"error\":\"" + error + "\"}");
        assertEquals(expected, refusal());
    }

    @Test
    void refusesAnUnreadableRefusal() {
        status = 400;
        answers.put("/api/chat", "?");
        assertEquals(Code.UNAVAILABLE, refusal());
    }

    @Test
    void PRS_08_S4_refusesTheCountOfARuntimeReplacedDuringTheMeasure() {
        nextDigest = OTHER_DIGEST;
        assertEquals(Code.UNAVAILABLE, refusal());
        assertEquals(1, chats.size());
    }

    @Test
    void sendsNothingToAnotherRuntimeNorToAnEngineWhoseCloudIsNotDisabled() {
        digest = OTHER_DIGEST;
        assertEquals(Code.UNAVAILABLE, refusal());
        digest = TestProfiles.DIGEST;
        answers.put("/api/status", "{}");
        assertEquals(Code.UNAVAILABLE, refusal());
        assertEquals(List.of(), chats);
    }

    @Test
    void refusesAnEngineOutsideLoopback() {
        OllamaInstructionProbe remote = new OllamaInstructionProbe(
                new OllamaInstructionProbe.Settings(URI.create("http://192.0.2.1:11434"), Set.of(), ENOUGH), JSON);
        assertThrows(IllegalStateException.class, () -> remote.count(PROFILE, ENOUGH));
    }

    /** The summaries of a profile whose instruction exceeds its context in bytes: ready after one measure, then served. */
    @Test
    void PRS_08_S1_warmsUpAProfileWithALongInstruction() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1);
        // Read by the measure and by the summaries alike: a normal stop with a count.
        answers.put("/api/chat", "{\"message\":{\"content\":\"Sortie.\"},\"done\":true,\"done_reason\":\"stop\",\"prompt_eval_count\":1000}");
        try (InstructionMeter meter = new InstructionMeter(probe(), gate, ENOUGH, ENOUGH, System::nanoTime)) {
            OllamaAdapter adapter = summaries(meter);
            try (ModelKeeper keeper = new ModelKeeper(adapter, gate, Duration.ofMillis(5), ENOUGH, () -> meter.awaitCount(PROFILE))) {
                keeper.start();
                long deadline = System.nanoTime() + ENOUGH.toNanos();
                while (!keeper.ready(ENOUGH)) {
                    assertTrue(System.nanoTime() < deadline, "never ready");
                    Thread.sleep(5);
                }
            }
            assertEquals(2, chats.size(), "one measure, one warm-up");
            assertFalse(chats.getLast().contains("truncate"));
            // 4,096 tokens of context, 256 of output, 64 of template, 1,000 of instruction and 19 of delimiters leave 2,757.
            adapter.summarize("a".repeat(2_757), null, ENOUGH, TestLoads.NONE);
            GatewayFailure refusal = assertThrows(GatewayFailure.class, () -> adapter.summarize("a".repeat(2_758), null, ENOUGH, TestLoads.NONE));
            assertEquals(Code.CONTEXT_LIMIT, refusal.code());
            assertEquals(3, chats.size());
        }
    }

    /** One failed measure per period, however long it lasts: the warm-up must not ask for a second one. */
    @Test
    void PRS_08_S5_measuresOncePerPeriodAnInstructionLongerThanTheContext() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1);
        status = 400;
        answers.put("/api/chat", "{\"error\":\"request exceeds the available context size\"}");
        CountDownLatch refused = new CountDownLatch(1);
        try (InstructionMeter meter = new InstructionMeter(probe(), gate, ENOUGH, ENOUGH, System::nanoTime);
                ModelKeeper keeper = new ModelKeeper(summaries(meter), gate, Duration.ofHours(1), ENOUGH, () -> {
                    boolean obtained = meter.awaitCount(PROFILE);
                    refused.countDown();
                    return obtained;
                })) {
            keeper.start();
            assertTrue(refused.await(ENOUGH.toSeconds(), TimeUnit.SECONDS), "the warm-up never failed");
            assertFalse(keeper.ready(ENOUGH));
            assertEquals(OptionalInt.empty(), meter.tokens(PROFILE));
            assertFalse(meter.awaitCount(PROFILE));
            assertEquals(1, chats.size());
            assertEquals(0, gate.active());
        }
    }

    /** The summaries follow the same rule as the generations, with a bound of their own (PRS-09). */
    @Test
    void PRS_09_S1_S2_defersASummaryUntilTheCountAndRefusesATextTooLongWithoutIt() throws InterruptedException {
        AtomicInteger requests = new AtomicInteger();
        InstructionCounts none = new InstructionCounts() {
            @Override
            public OptionalInt tokens(ModelProfile profile) {
                return OptionalInt.empty();
            }

            @Override
            public void request(ModelProfile profile) {
                requests.incrementAndGet();
            }
        };
        OllamaAdapter adapter = summaries(none);
        adapter.modelLoad().run(ENOUGH);
        String longest = "a".repeat(3_757);
        assertEquals(Code.UNAVAILABLE, assertThrows(GatewayFailure.class, () -> adapter.summarize(longest, null, ENOUGH, TestLoads.NONE)).code());
        assertEquals(1, requests.get());
        assertEquals(Code.CONTEXT_LIMIT, assertThrows(GatewayFailure.class, () -> adapter.summarize(longest + "a", null, ENOUGH, TestLoads.NONE)).code());
        assertEquals(1, requests.get());
        assertEquals(List.of(), chats);
    }

    private OllamaAdapter summaries(InstructionCounts counts) {
        return new OllamaAdapter(new OllamaAdapter.Settings(engine(), Set.of(), PROFILE, Optional.empty(), new SummaryPrompt("<article>{text}</article>"), 42, ENOUGH),
                JSON, counts);
    }

    private Code refusal() {
        return assertThrows(GatewayFailure.class, () -> probe().count(PROFILE, ENOUGH)).code();
    }

    private OllamaInstructionProbe probe() {
        return new OllamaInstructionProbe(new OllamaInstructionProbe.Settings(engine(), Set.of(), Duration.ofMinutes(5)), JSON);
    }

    private URI engine() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    private static String counted(String count) {
        return "{\"message\":{\"content\":\"Ok\"},\"done\":true,\"done_reason\":\"length\",\"prompt_eval_count\":" + count + "}";
    }
}
