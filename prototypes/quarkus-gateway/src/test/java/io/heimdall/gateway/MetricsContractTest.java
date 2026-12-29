package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** OBS-01 to OBS-03 through the HTTP contract, on the simulated engine. Texts and tokens are synthetic. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class MetricsContractTest {

    private static final String METRICS = "/v1/metrics";
    private static final String GENERATIONS = "/v1/generations";
    private static final String ARGOS = "test-token-argos-test-token-argos";
    private static final String ATLAS = "test-token-atlas-test-token-atlas";
    private static final String MINOS = "test-token-minos-test-token-minos";
    private static final String GENERATION = "{\"usage\":\"fiche\",\"instruction\":\"Consigne.\",\"text\":\"Texte.\"}";

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/")
    URI root;

    private PublishedMetrics before;

    @BeforeEach
    void resetOnceTheModelIsWarm() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
        awaitIdle();
        before = PublishedMetrics.read();
    }

    @Test
    void OBS_03_S1_refusesAReaderWithoutTokenThenWithoutTheRight() {
        given().get(METRICS).then().statusCode(401).body("code", equalTo("UNAUTHENTICATED")).body("$", aMapWithSize(2));
        given().auth().oauth2("inconnu").get(METRICS).then().statusCode(401).body("code", equalTo("UNAUTHENTICATED"));
        given().auth().oauth2(ARGOS).get(METRICS).then().statusCode(403).body("code", equalTo("FORBIDDEN")).body("$", aMapWithSize(2));
    }

    @Test
    void OBS_03_S2_givesTheCountersToTheRightAloneWithoutAnyOperation() {
        post("/v1/summaries", ARGOS, "{\"text\":\"a\"}", null).statusCode(200);
        FakeEngine.reset();
        ValidatableResponse response = given().auth().oauth2(PublishedMetrics.TOKEN).get(METRICS).then().statusCode(200)
                .body("$", aMapWithSize(3)).body("since", notNullValue());
        assertFalse(Instant.parse(response.extract().path("since")).isAfter(Instant.now()));
        assertEquals(Map.of("argos summary OK", 1), PublishedMetrics.read().requestsSince(before));
        post("/v1/summaries", PublishedMetrics.TOKEN, "{\"text\":\"a\"}", null).statusCode(403);
        post("/v1/vectors", PublishedMetrics.TOKEN, "{\"texts\":[\"a\"]}", null).statusCode(403);
        post(GENERATIONS, PublishedMetrics.TOKEN, GENERATION, null).statusCode(403);
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    @Test
    void readsTheCountersWhileTheOnlySlotIsTaken() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(5))) {
            PublishedMetrics.read();
        }
    }

    @Test
    void T06_showsNeitherATextNorATokenNorAnOutputNorAnIdentifier() {
        FakeEngine.set("answer", FakeEngine.COMPLETE.replace("Trois", "SENTINELLE-SORTIE"));
        String id = post("/v1/summaries", ARGOS, "{\"text\":\"SENTINELLE-TEXTE\"}", null).statusCode(200).extract().path("requestId");
        post("/v1/summaries", "SENTINELLE-JETON", "{\"text\":\"a\"}", null).statusCode(401);
        post(GENERATIONS, ATLAS, GENERATION.replace("Consigne", "SENTINELLE-CONSIGNE"), null).statusCode(200);
        post(GENERATIONS, ATLAS, GENERATION.replace("fiche", "sentinelle-usage"), null).statusCode(403);
        String body = given().auth().oauth2(PublishedMetrics.TOKEN).get(METRICS).then().statusCode(200).extract().asString();
        assertEquals(Map.of("argos summary OK", 1, "unknown summary UNAUTHENTICATED", 1, "atlas generation OK", 1,
                "atlas generation FORBIDDEN", 1), PublishedMetrics.read().requestsSince(before));
        for (String forbidden : List.of("sentinelle", "test-token", "fiche", id)) {
            assertFalse(body.toLowerCase(java.util.Locale.ROOT).contains(forbidden), forbidden);
        }
    }

    @Test
    void OBS_02_addsTheTimeOfTheEngineForAnAdmittedRequestOnly() {
        FakeEngine.set("delay", "120");
        post("/v1/summaries", ARGOS, "{\"text\":\"a\"}", null).statusCode(200);
        PublishedMetrics served = PublishedMetrics.read();
        assertEquals(1, served.admittedSince(before, "argos summary"));
        assertTrue(served.engineMs().get("argos summary") - before.engineMs().getOrDefault("argos summary", 0) >= 119);
        post("/v1/summaries", ARGOS, "{", null).statusCode(400);
        PublishedMetrics refused = PublishedMetrics.read();
        assertEquals(served.admitted(), refused.admitted());
        assertEquals(served.engineMs(), refused.engineMs());
    }

    /** Every end of a generation, whole or streamed: the line and the counter agree, and none counts twice. */
    @Test
    void OBS_01_countsEveryEndOfAGenerationAsItsLogLineTellsIt() throws IOException, InterruptedException {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.GenerationResource")) {
            post(GENERATIONS, ATLAS, GENERATION, null).statusCode(200);
            post(GENERATIONS, ATLAS, GENERATION, "text/event-stream").statusCode(200);
            post(GENERATIONS, ARGOS, GENERATION, "text/event-stream").statusCode(403);
            post(GENERATIONS, "inconnu", GENERATION, null).statusCode(401);
            post(GENERATIONS, ATLAS, "{", "text/event-stream").statusCode(400);
            FakeEngine.set("stream.answer", String.join("\n", FakeEngine.fragment("Trois "), FakeEngine.end("length")));
            // Cut after its first fragment: the status says 200 and the outcome comes at the end of the stream.
            post(GENERATIONS, ATLAS, GENERATION, "text/event-stream").statusCode(200);
            FakeEngine.set("status", "500");
            post(GENERATIONS, ATLAS, GENERATION, "text/event-stream").statusCode(503);
            FakeEngine.set("status", "200");
            try (AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(5))) {
                post(GENERATIONS, ATLAS, GENERATION, null).statusCode(429);
            }
            leaveAnOpenStream();
            FakeEngine.set("delay", "1400");
            RawConnection.leaveDuringInference(root, GENERATIONS, ATLAS, GENERATION, FakeEngine::calls);
            while (log.lines().size() < 10) {
                Thread.sleep(5);
            }
            awaitIdle();
            PublishedMetrics.assertAgree(before, log.lines());
            PublishedMetrics after = PublishedMetrics.read();
            assertEquals(Map.of("atlas generation OK", 2, "argos generation FORBIDDEN", 1, "unknown generation UNAUTHENTICATED", 1,
                    "atlas generation INVALID_INPUT", 1, "atlas generation BAD_RESPONSE", 1, "atlas generation UNAVAILABLE", 1,
                    "atlas generation BUSY", 1, "atlas generation CANCELLED", 2), after.requestsSince(before));
            // Admitted: the two served, the cut one, the failed one and the two departures.
            assertEquals(6, after.admittedSince(before, "atlas generation"));
        } finally {
            FakeEngine.set("stream.hold", "0");
        }
    }

    @Test
    void OBS_01_countsAVectorBatchUnderItsOwnOperation() {
        post("/v1/vectors", MINOS, "{\"texts\":[\"a\"]}", null).statusCode(200);
        PublishedMetrics after = PublishedMetrics.read();
        assertEquals(Map.of("minos vectors OK", 1), after.requestsSince(before));
        assertEquals(1, after.admittedSince(before, "minos vectors"));
    }

    @Test
    void countsItsOwnReadings() {
        given().auth().oauth2(ARGOS).get(METRICS).then().statusCode(403);
        PublishedMetrics after = PublishedMetrics.read();
        assertEquals(before.requests().getOrDefault("vigie metrics OK", 0) + 1, after.requests().get("vigie metrics OK"));
        assertEquals(before.requests().getOrDefault("argos metrics FORBIDDEN", 0) + 1, after.requests().get("argos metrics FORBIDDEN"));
    }

    /** Leaves once the first event came, while the engine is silent. */
    private void leaveAnOpenStream() throws IOException {
        FakeEngine.set("stream.answer", FakeEngine.STREAMED);
        FakeEngine.set("stream.hold", "1");
        try (RawConnection client = new RawConnection(root)) {
            client.write("POST " + GENERATIONS + " HTTP/1.1\r\nHost: " + root.getHost() + ":" + root.getPort()
                    + "\r\nContent-Type: application/json\r\nAccept: text/event-stream\r\nAuthorization: Bearer " + ATLAS
                    + "\r\nContent-Length: " + GENERATION.length() + "\r\n\r\n" + GENERATION);
            assertTrue(client.readUntil("\n\n", Duration.ofSeconds(15)).startsWith("HTTP/1.1 200"), "no stream");
        }
    }

    private void awaitIdle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
    }

    /** @param accept accepted media type, or {@code null} for the default one */
    private static ValidatableResponse post(String path, String token, String body, String accept) {
        var request = given().auth().oauth2(token).contentType("application/json").body(body);
        return (accept == null ? request : request.accept(accept)).post(path).then();
    }
}
