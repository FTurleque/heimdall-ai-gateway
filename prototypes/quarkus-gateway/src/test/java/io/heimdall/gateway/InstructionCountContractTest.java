package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.InstructionMeter;
import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * PRS-08 and PRS-09 through the HTTP contract, with a profile whose instruction exceeds its context in bytes. A count
 * lasts as long as the service: each test has a profile, hence a usage, of its own.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(InstructionCountContractTest.LongInstructions.class)
@Timeout(30)
class InstructionCountContractTest {

    private static final List<String> USAGES = List.of("borne", "flux", "trop-long", "echec", "courte", "remplace");

    /** Two active slots: a request reaches the engine while a measure holds one of them. */
    public static class LongInstructions implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            Map<String, String> settings = new HashMap<>(Map.of("heimdall.admission.active", "2"));
            try {
                String manifest = Files.readString(Path.of("src/test/resources/profiles/embedded-generation.yaml"));
                Path folder = Files.createDirectories(Path.of("target/instruction-count"));
                for (String usage : USAGES) {
                    Path own = folder.resolve(usage + ".yaml");
                    Files.writeString(own, manifest.replaceFirst("(?m)^id: .*$", "id: essai-" + usage));
                    settings.put("heimdall.clients.borealis.generation." + usage + ".profile-manifest", own.toString().replace('\\', '/'));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return settings;
        }
    }

    private static final String TOKEN = "test-token-borealis-test-token-borealis";
    private static final String MARKER = "BALISE-INSTRUCTION";
    /** 4,096 tokens of context, 256 of output, 64 of template and 1,000 counted for the instruction leave this many bytes. */
    private static final int ROOM = 2_776;
    /** Bytes the same context leaves to a text without any instruction. */
    private static final int ROOM_WITHOUT_INSTRUCTION = 3_776;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/v1/generations")
    URI endpoint;

    @BeforeEach
    void longInstruction() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
        await(() -> gate.active() == 0);
        FakeEngine.reset();
        FakeEngine.set("show." + FakeEngine.EMBEDDED_MODEL, "{\"system\":\"" + MARKER + "i".repeat(5_000) + "\"}");
    }

    @AfterEach
    void release() throws InterruptedException {
        FakeEngine.set("count.hold", "0");
        await(() -> gate.active() == 0);
    }

    @Test
    void PRS_09_S1_PRS_08_S1_S2_S3_defersRequestsUntilOneMeasureThenAppliesItsExactBound() throws Exception {
        FakeEngine.set("count.hold", "1");
        try (LogCapture log = new LogCapture(InstructionMeter.class.getName())) {
            refused(post("borne", ROOM), 503, "UNAVAILABLE");
            await(() -> FakeEngine.counts() == 1);
            refused(post("borne", ROOM), 503, "UNAVAILABLE");
            FakeEngine.set("count.hold", "0");
            await(() -> !log.lines().isEmpty());
            assertEquals(List.of("profile instruction counted: profile=essai-borne version=0.1.0 tokens=1000"), log.lines());
        }
        assertEquals(1, FakeEngine.counts());
        assertEquals(0, FakeEngine.calls());
        JsonNode measure = JSON.readTree(FakeEngine.get("count.body"));
        assertFalse(measure.has("options") || measure.has("system"));
        assertEquals(JSON.readTree("[{\"role\":\"user\",\"content\":\"Ok\"}]"), measure.path("messages"));
        post("borne", ROOM).statusCode(200).header("Heimdall-Profile", equalTo("essai-borne@0.1.0"));
        refused(post("borne", ROOM + 1), 422, "CONTEXT_LIMIT");
        assertEquals(1, FakeEngine.calls());
        assertEquals(1, FakeEngine.counts());
        assertFalse(FakeEngine.get("body").contains("truncate"));
    }

    @Test
    void PRS_08_S1_PRS_09_S1_appliesToAStream() throws Exception {
        SseClient.Reply deferred = SseClient.post(endpoint, TOKEN, body("flux", ROOM));
        assertEquals(503, deferred.status());
        assertTrue(deferred.body().contains("UNAVAILABLE"));
        awaitMeasure(1);
        SseClient.Reply served = SseClient.post(endpoint, TOKEN, body("flux", ROOM));
        assertEquals(200, served.status());
        assertEquals(List.of("Trois ", "faits ", "conservés."), served.fragments());
        assertEquals(422, SseClient.post(endpoint, TOKEN, body("flux", ROOM + 1)).status());
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void PRS_09_S2_refusesForGoodATextTooLongWithoutTheInstruction() {
        refused(post("trop-long", ROOM_WITHOUT_INSTRUCTION + 1), 422, "CONTEXT_LIMIT");
        assertEquals(0, FakeEngine.counts());
        refused(post("trop-long", ROOM_WITHOUT_INSTRUCTION), 503, "UNAVAILABLE");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void PRS_09_S3_measuresAgainAfterAFailure() throws InterruptedException {
        try (LogCapture log = new LogCapture(InstructionMeter.class.getName())) {
            FakeEngine.set("count.status", "500");
            deferUntilMeasured("echec", 1);
            deferUntilMeasured("echec", 2);
            FakeEngine.set("count.status", "200");
            FakeEngine.set("count.answer", FakeEngine.COMPLETE);
            deferUntilMeasured("echec", 3);
            FakeEngine.set("count.answer", FakeEngine.counted(1_000));
            deferUntilMeasured("echec", 4);
            await(() -> log.lines().size() >= 3);
            assertEquals(List.of("profile instruction not counted: profile=essai-echec version=0.1.0 cause=UNAVAILABLE",
                    "profile instruction not counted: profile=essai-echec version=0.1.0 cause=BAD_RESPONSE",
                    "profile instruction counted: profile=essai-echec version=0.1.0 tokens=1000"), log.lines());
        }
        post("echec", ROOM).statusCode(200);
    }

    @Test
    void PRS_09_S4_measuresNothingWhenTheBytesOfTheInstructionFit() {
        FakeEngine.set("show." + FakeEngine.EMBEDDED_MODEL, "{\"system\":\"" + "i".repeat(1_000) + "\"}");
        post("courte", ROOM).statusCode(200);
        assertEquals(0, FakeEngine.counts());
    }

    @Test
    void PRS_08_S4_dropsTheCountOfARuntimeReplacedDuringTheMeasure() throws InterruptedException {
        FakeEngine.set("count.hold", "1");
        refused(post("remplace", ROOM), 503, "UNAVAILABLE");
        await(() -> FakeEngine.counts() == 1);
        FakeEngine.set("runtime.digest", FakeEngine.OTHER_DIGEST);
        FakeEngine.set("count.hold", "0");
        awaitMeasure(1);
        FakeEngine.set("runtime.digest", FakeEngine.DIGEST);
        deferUntilMeasured("remplace", 2);
        post("remplace", ROOM).statusCode(200);
    }

    /** Repeats a deferred request until its measure starts: the previous one frees its slot just before it lets another start. */
    private void deferUntilMeasured(String usage, int rank) throws InterruptedException {
        while (FakeEngine.counts() < rank) {
            refused(post(usage, ROOM), 503, "UNAVAILABLE");
            // A measure that started shows well within this time: a second request must not ask for one more.
            long patience = System.nanoTime() + 1_000_000_000L;
            while (FakeEngine.counts() < rank && System.nanoTime() < patience) {
                Thread.sleep(5);
            }
        }
        awaitMeasure(rank);
    }

    /** Waits for the end of a measure: the engine received it and its slot is free. */
    private void awaitMeasure(int rank) throws InterruptedException {
        await(() -> FakeEngine.counts() == rank && gate.active() == 0);
    }

    private static ValidatableResponse post(String usage, int bytes) {
        return given().header("Authorization", "Bearer " + TOKEN).contentType("application/json").body(body(usage, bytes))
                .post("/v1/generations").then();
    }

    private static String body(String usage, int bytes) {
        return "{\"usage\":\"" + usage + "\",\"text\":\"" + "a".repeat(bytes) + "\"}";
    }

    private static void refused(ValidatableResponse response, int status, String code) {
        String body = response.statusCode(status).body("code", equalTo(code)).extract().asString();
        assertFalse(body.contains(MARKER), body);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "condition not met in time");
            Thread.sleep(5);
        }
    }
}
