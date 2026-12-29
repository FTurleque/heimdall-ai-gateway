package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Bounds of a usage through the HTTP contract, whole and streamed, on the simulated engine (BRN-01 to BRN-04). The
 * application starts with a usage at both ceilings (BRN-03-S1).
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(UsageBoundsContractTest.Bounds.class)
@Timeout(60)
class UsageBoundsContractTest {

    /** Three usages of one model: above the common bounds, below them, and {@code fiche}, which declares none. */
    public static class Bounds implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            String usages = "heimdall.clients.atlas.generation.";
            return Map.of("heimdall.generation.max-total-ceiling", "20S", "heimdall.generation.max-output-length-ceiling", "8000",
                    usages + "longue.model", "modele-fiche", usages + "longue.max-total", "20S", usages + "longue.max-output-length", "8000",
                    usages + "breve.model", "modele-fiche", usages + "breve.max-total", "500ms", usages + "breve.max-output-length", "10");
        }
    }

    private static final String PATH = "/v1/generations";
    private static final String ATLAS = "test-token-atlas-test-token-atlas";

    @Inject
    AdmissionGate gate;

    @TestHTTPResource(PATH)
    URI endpoint;

    @BeforeEach
    void idle() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot: it must be over before a test counts the calls.
        PromptStrategyContractTest.awaitReadiness(200);
        awaitIdle();
        FakeEngine.reset();
    }

    @Test
    void BRN_01_S1_S2_servesTheSameEngineToTheUsageThatDeclaresALongerTotalTimeOnly() {
        // Between the common total time of the tests, 1,500 ms, and the one of this usage, 20 s.
        FakeEngine.set("delay", "2500");
        post(ATLAS, body("longue")).statusCode(200).body("text", equalTo("Trois faits conservés."));
        assertEquals(1, FakeEngine.calls());
        refused(post(ATLAS, body("fiche")), 504, "TIMEOUT").body("$", aMapWithSize(2));
        assertEquals(2, FakeEngine.calls());
        assertEquals(0, gate.active());
    }

    @Test
    void BRN_01_cutsTheEngineAtAShorterTotalTime() {
        FakeEngine.set("delay", "1000");
        refused(post(ATLAS, body("breve")), 504, "TIMEOUT");
        post(ATLAS, body("fiche")).statusCode(200);
        assertEquals(2, FakeEngine.calls());
    }

    @Test
    void BRN_02_boundsTheOutputByTheLengthOfItsUsage() {
        String emoji = Character.toString(0x1F600);
        for (String[] served : new String[][] {{"longue", emoji.repeat(8_000)}, {"breve", "dix points"}, {"fiche", "S".repeat(4_000)}}) {
            FakeEngine.set("answer", answer(" " + served[1] + "\\n"));
            post(ATLAS, body(served[0])).statusCode(200).body("text", equalTo(served[1]));
            FakeEngine.set("answer", answer(served[1] + "+"));
            refused(post(ATLAS, body(served[0])), 502, "BAD_RESPONSE").body("$", aMapWithSize(2));
        }
        assertEquals(6, FakeEngine.calls());
    }

    @Test
    void BRN_04_S1_S2_refusesARequestThatCarriesABoundWithoutInference() {
        for (String field : List.of("timeout", "deadline", "maxLength", "maxTotal", "maxOutputLength")) {
            for (String value : List.of("1", "\"60S\"", "null")) {
                String body = "{\"usage\":\"longue\",\"instruction\":\"a\",\"text\":\"b\",\"" + field + "\":" + value + "}";
                refused(post(ATLAS, body), 400, "INVALID_INPUT");
            }
        }
        assertEquals(0, FakeEngine.calls());
        post(ATLAS, body("longue")).statusCode(200);
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void BRN_01_S3_endsAStreamAtTheTotalTimeOfItsUsageAndFreesTheSlot() throws InterruptedException {
        // The engine stays silent after its first fragment: only a total time ends the stream. GenerateStreamUseCaseTest
        // proves that it is the one of the usage.
        FakeEngine.set("stream.hold", "1");
        try {
            SseClient.Reply reply = SseClient.post(endpoint, ATLAS, body("breve"));
            assertEquals(List.of("fragment", "error"), reply.names());
            assertFailure(reply.last(), "TIMEOUT");
            awaitIdle();
            assertEquals(1, FakeEngine.calls());
        } finally {
            FakeEngine.set("stream.hold", "0");
        }
    }

    @Test
    void BRN_01_S1_S2_streamsBeyondTheCommonTotalTimeForTheUsageThatDeclaresIt() {
        // Three pauses of 700 ms outlast the common total time of the tests, 1,500 ms.
        FakeEngine.set("stream.delay", "700");
        assertEquals(List.of("fragment", "fragment", "fragment", "done"),
                SseClient.post(endpoint, ATLAS, body("longue")).names());
        SseClient.Reply common = SseClient.post(endpoint, ATLAS, body("fiche"));
        assertFailure(common.last(), "TIMEOUT");
        assertEquals(2, FakeEngine.calls());
    }

    /** One code point per line, each line as long as the engine writes it: no bound in bytes comes before the length. */
    @Test
    void BRN_02_S1_S2_boundsAStreamedOutputByTheLengthOfItsUsage() {
        String line = "{\"model\":\"" + "m".repeat(40) + "\",\"created_at\":\"2026-01-01T00:00:00.000000000Z\",\"message\":{\"role\":\"assistant\","
                + "\"content\":\"T\"},\"done\":false}\n";
        FakeEngine.set("stream.answer", line.repeat(8_000) + FakeEngine.end("stop"));
        SseClient.Reply whole = SseClient.post(endpoint, ATLAS, body("longue"));
        assertEquals("done", whole.names().getLast());
        assertEquals(8_000, whole.fragments().size());
        FakeEngine.set("stream.answer", line.repeat(8_001) + FakeEngine.end("stop"));
        SseClient.Reply above = SseClient.post(endpoint, ATLAS, body("longue"));
        assertFailure(above.last(), "BAD_RESPONSE");
        assertEquals(8_000, above.fragments().size());
    }

    @Test
    void BRN_02_S3_boundsAStreamedOutputByTheCommonLengthForAUsageWithoutItsOwn() {
        FakeEngine.set("stream.answer", FakeEngine.fragment("T".repeat(4_000)) + "\n" + FakeEngine.end("stop"));
        SseClient.Reply atTheBound = SseClient.post(endpoint, ATLAS, body("fiche"));
        assertEquals(List.of("fragment", "done"), atTheBound.names());
        assertEquals(List.of("T".repeat(4_000)), atTheBound.fragments());
        FakeEngine.set("stream.answer", FakeEngine.fragment("T".repeat(4_001)) + "\n" + FakeEngine.end("stop"));
        SseClient.Reply common = SseClient.post(endpoint, ATLAS, body("fiche"));
        assertEquals(502, common.status());
        assertEquals("BAD_RESPONSE", common.json().path("code").asText());
        assertEquals(List.of("fragment", "done"), SseClient.post(endpoint, ATLAS, body("longue")).names());
    }

    /** Bounded by the timeout of the class. */
    private void awaitIdle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
    }

    /** Engine answer whose content is the given JSON string fragment. */
    private static String answer(String escaped) {
        return "{\"message\":{\"content\":\"" + escaped + "\"},\"done\":true,\"done_reason\":\"stop\"}";
    }

    private static String body(String usage) {
        return "{\"usage\":\"" + usage + "\",\"instruction\":\"Consigne synthétique.\",\"text\":\"Texte synthétique.\"}";
    }

    private static ValidatableResponse post(String token, String body) {
        return given().auth().oauth2(token).contentType("application/json").body(body).post(PATH).then();
    }

    private static ValidatableResponse refused(ValidatableResponse response, int status, String code) {
        return response.statusCode(status).body("code", equalTo(code)).body("requestId", notNullValue());
    }

    private static void assertFailure(SseClient.Event event, String code) {
        assertEquals("error", event.name());
        assertEquals(code, event.data().path("code").asText());
    }
}
