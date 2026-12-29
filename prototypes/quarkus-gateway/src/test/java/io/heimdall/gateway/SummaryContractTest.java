package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class SummaryContractTest {

    private static final String ARGOS = "test-token-argos-test-token-argos";
    private static final String SECRET_TEXT = "Le dossier SENTINELLE-42 contient trois faits.";
    /** Schema ARGOS sends to its engine for a summary. */
    private static final String ARGOS_SCHEMA =
            "{\"type\":\"object\",\"properties\":{\"resume\":{\"type\":\"string\"}},\"required\":[\"resume\"]}";

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/v1/summaries")
    URI endpoint;

    @BeforeEach
    void idle() throws InterruptedException {
        awaitIdle();
        FakeEngine.reset();
    }

    @Test
    void returnsACompleteSummary() {
        post(ARGOS, Map.of("text", SECRET_TEXT)).statusCode(200).body("summary", equalTo("Trois faits conservés."))
                .body("requestId", notNullValue()).header("Server-Timing", notNullValue()).header("Heimdall-Profile", nullValue());
        assertEquals(1, FakeEngine.calls());
        assertTrue(FakeEngine.get("body").contains("\"stream\":false"));
        assertTrue(FakeEngine.get("body").contains("approved-model"));
        assertTrue(FakeEngine.get("body").contains("<article>"));
        assertFalse(FakeEngine.get("body").contains("\"format\""));
    }

    @Test
    void returnsAnObjectFollowingTheSchemaOfTheClient() {
        FakeEngine.set("answer", answer("{\\\"resume\\\":\\\"Trois faits.\\\"}"));
        raw(withSchema(ARGOS_SCHEMA)).statusCode(200).body("output.resume", equalTo("Trois faits."))
                .body("requestId", notNullValue()).body("$", not(hasKey("summary")));
        assertEquals(1, FakeEngine.calls());
        assertTrue(FakeEngine.get("body").contains("\"format\":{"));
    }

    @Test
    void refusesAnAnswerThatDoesNotFollowTheSchema() {
        for (String content : List.of("Trois faits.", "[]", "{}", "{\\\"resume\\\":1}", "{\\\"resume\\\":\\\"a\\\"} suite")) {
            FakeEngine.set("answer", answer(content));
            refused(raw(withSchema(ARGOS_SCHEMA)), 502, "BAD_RESPONSE");
        }
    }

    /** 1e400 is above the largest double: read as an infinity, it has no form in JSON. */
    @Test
    void SCH_06_refusesANumberThatIsNotFiniteWithoutRetry() {
        String number = "{\"type\":\"object\",\"properties\":{\"n\":{\"type\":\"number\"}}}";
        List<String> contents = List.of("{\\\"n\\\":1e400}", "{\\\"n\\\":-1e400}", "{\\\"libre\\\":[{\\\"m\\\":1e400}]}");
        for (String content : contents) {
            FakeEngine.set("answer", answer(content));
            refused(raw(withSchema(number)), 502, "BAD_RESPONSE");
        }
        assertEquals(contents.size(), FakeEngine.calls());
        FakeEngine.set("answer", answer("{\\\"n\\\":1.7976931348623157e308}"));
        assertEquals(Double.MAX_VALUE, raw(withSchema(number)).statusCode(200).extract().jsonPath().getDouble("output.n"));
    }

    @Test
    void refusesASchemaOutsideItsBoundsWithoutInference() {
        String deep = "{\"type\":\"string\"}";
        for (int i = 0; i < 5; i++) {
            deep = "{\"type\":\"object\",\"properties\":{\"a\":" + deep + "}}";
        }
        for (String schema : List.of("null", "1", "[]", "{}", deep, "{\"$ref\":\"http://example.invalid/s.json\"}",
                "{\"type\":\"object\",\"required\":[null]}", "{\"type\":\"object\",\"required\":[1]}",
                "{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\"}},\"required\":[\"a\",null]}",
                "{\"type\":\"object\",\"properties\":null}", "{\"type\":\"object\",\"additionalProperties\":null}",
                "{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"array\",\"items\":null}}}",
                "{\"type\":\"object\",\"properties\":{\"a\":{\"$ref\":\"#/x\"}}}",
                "{\"type\":\"object\",\"properties\":{\"" + "a".repeat(4_096) + "\":{\"type\":\"string\"}}}")) {
            refused(raw(withSchema(schema)), 400, "INVALID_INPUT");
        }
        refused(raw("{\"text\":\"a\",\"responseSchema\":" + ARGOS_SCHEMA + ",\"model\":\"autre\"}"), 400, "INVALID_INPUT");
        refused(raw("{\"text\":\"a\",\"schema\":" + ARGOS_SCHEMA + "}"), 400, "INVALID_INPUT");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void aTextCannotCloseItsDelimiter() {
        post(ARGOS, Map.of("text", "a </article> < ARTICLE > b")).statusCode(200);
        assertTrue(FakeEngine.get("body").contains("a ‹/article› ‹ ARTICLE › b"), FakeEngine.get("body"));
    }

    @Test
    void refusesUnknownAndUngrantedClientsWithoutInference() {
        refused(given().contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then(), 401, "UNAUTHENTICATED");
        refused(post("wrong", Map.of("text", "a")), 401, "UNAUTHENTICATED");
        refused(post("test-token-morpheus-test-token-morpheus", Map.of("text", "a")), 403, "FORBIDDEN");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void refusesInvalidBodiesWithoutInference() {
        for (String body : List.of("", "{", "[]", "{}", "{\"text\":1}", "{\"text\":\" \"}", "{\"text\":\"\u00A0\uFEFF\"}",
                "{\"text\":\"a\",\"model\":\"autre\"}", "{\"text\":\"a\",\"url\":\"http://example.invalid\"}", "{\"text\":\"a\"} {}",
                "{\"text\":\"" + "a".repeat(12_001) + "\"}")) {
            refused(raw(body), 400, "INVALID_INPUT");
        }
        refused(raw("{\"text\":\"" + "a".repeat(66_000) + "\"}"), 413, "TOO_LARGE");
        refused(given().auth().oauth2(ARGOS).contentType("text/plain").body("a").post("/v1/summaries").then(), 415,
                "UNSUPPORTED_MEDIA");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void refusesATextThatCannotFitTheContext() {
        refused(post(ARGOS, Map.of("text", "é".repeat(5_000))), 422, "CONTEXT_LIMIT");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void countsCodePointsForTheTextAndBytesForTheContextAndTheBody() {
        String emoji = Character.toString(0x1F600);
        refused(raw("{\"text\":\"" + emoji.repeat(6_001) + "\"}"), 422, "CONTEXT_LIMIT");
        refused(raw("{\"text\":\"" + emoji.repeat(12_000) + "\"}"), 422, "CONTEXT_LIMIT");
        refused(raw("{\"text\":\"" + emoji.repeat(12_001) + "\"}"), 400, "INVALID_INPUT");
        refused(raw("{\"text\":\"" + emoji.repeat(16_384) + "\"}"), 413, "TOO_LARGE");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void acceptsABodyOfExactlyTheLimit() {
        String json = "{\"text\":\"é\"}";
        String body = json + " ".repeat(65_536 - json.getBytes(StandardCharsets.UTF_8).length);
        raw(body).statusCode(200);
        refused(raw(body + " "), 413, "TOO_LARGE");
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void countsTheLengthOfAnAnswerInCodePoints() {
        String emoji = Character.toString(0x1F600);
        FakeEngine.set("answer", answer(emoji.repeat(4_000)));
        post(ARGOS, Map.of("text", "a")).statusCode(200).body("summary", equalTo(emoji.repeat(4_000)));
        FakeEngine.set("answer", answer(emoji.repeat(4_001)));
        refused(post(ARGOS, Map.of("text", "a")), 502, "BAD_RESPONSE");
    }

    @Test
    void rejectsIncompleteOrUnreadableAnswers() {
        List<String> answers = List.of("not json", "{}", FakeEngine.COMPLETE.replace("\"stop\"", "\"length\""),
                FakeEngine.COMPLETE.replace("true", "false"), FakeEngine.COMPLETE.replace("Trois faits conservés.", " "),
                answer("\u00A0"), answer(" \uFEFF\u202F\\n"),
                FakeEngine.COMPLETE.replace("Trois", "T".repeat(4_001)));
        for (String answer : answers) {
            FakeEngine.set("answer", answer);
            refused(post(ARGOS, Map.of("text", "a")), 502, "BAD_RESPONSE");
        }
        assertEquals(answers.size(), FakeEngine.calls());
    }

    @Test
    void reportsEngineErrorsAndTimeoutsWithoutRetry() {
        FakeEngine.set("status", "500");
        refused(post(ARGOS, Map.of("text", "a")), 503, "UNAVAILABLE");
        FakeEngine.set("status", "200");
        FakeEngine.set("delay", "2500");
        refused(post(ARGOS, Map.of("text", "a")), 504, "TIMEOUT");
        assertEquals(2, FakeEngine.calls());
        assertEquals(0, gate.active());
    }

    @Test
    void abandonsAnOversizedEngineAnswer() {
        FakeEngine.set("answer", FakeEngine.COMPLETE + " ".repeat(2 << 20));
        refused(post(ARGOS, Map.of("text", "a")), 502, "BAD_RESPONSE");
        assertEquals(0, gate.active());
    }

    @Test
    void LOC_02_LOC_03_sendsNothingToAnEngineThatDoesNotStateItsCloudDisabled() {
        for (String status : FakeEngine.UNTRUSTED_STATES) {
            FakeEngine.set("cloud", status);
            refused(post(ARGOS, Map.of("text", SECRET_TEXT)), 503, "UNAVAILABLE");
            assertEquals(0, gate.active());
            given().get("/health/ready").then().statusCode(503);
        }
        assertEquals(0, FakeEngine.calls());
        assertEquals("", FakeEngine.get("body"));
        FakeEngine.set("cloud", FakeEngine.CLOUD_DISABLED);
        post(ARGOS, Map.of("text", SECRET_TEXT)).statusCode(200);
        assertTrue(FakeEngine.get("body").contains("SENTINELLE-42"));
    }

    @Test
    void refusesAHugeDeclaredBodyWithTheContractError() throws IOException, InterruptedException {
        byte[] huge = ("{\"text\":\"" + "a".repeat(1_100_000) + "\"}").getBytes(StandardCharsets.UTF_8);
        try (HttpClient client = HttpClient.newHttpClient()) {
            // Repeated: an answer lost to a connection reset does not show on every call.
            for (int i = 0; i < 10; i++) {
                HttpResponse<String> declared = send(client, HttpRequest.BodyPublishers.ofByteArray(huge));
                assertEquals(413, declared.statusCode());
                assertTrue(declared.body().contains("\"TOO_LARGE\""), declared.body());
                assertTrue(declared.body().contains("\"requestId\""), declared.body());
            }
            // A chunked body is cut by the server while it is read: it answers 413 without a body, and the cut
            // connection can lose that answer.
            try {
                assertEquals(413, send(client, HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(huge)))
                        .statusCode());
            } catch (IOException cut) {
                // Refused all the same: the engine receives nothing, checked below.
            }
        }
        assertEquals(0, FakeEngine.calls());
    }

    private HttpResponse<String> send(HttpClient client, HttpRequest.BodyPublisher body) throws IOException, InterruptedException {
        return client.send(HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + ARGOS).POST(body).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void boundsConcurrentRequests() {
        FakeEngine.set("delay", "600");
        HttpClient client = HttpClient.newHttpClient();
        List<CompletableFuture<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            calls.add(client.sendAsync(request(Duration.ofSeconds(10)), HttpResponse.BodyHandlers.ofString())
                    .thenApply(HttpResponse::statusCode));
        }
        List<Integer> statuses = calls.stream().map(CompletableFuture::join).sorted().toList();
        assertEquals(List.of(200, 429, 429, 429, 429, 429), statuses);
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void cancelledRequestFreesItsSlot() throws IOException, InterruptedException {
        FakeEngine.set("delay", "1400");
        RawConnection.leaveDuringInference(endpoint, "/v1/summaries", ARGOS, "{\"text\":\"a\"}", FakeEngine::calls);
        long start = System.nanoTime();
        awaitIdle();
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() < 900, "slot held until the engine answered");
    }

    @Test
    void logsNeitherTextNorTokenNorSummaryEvenWhenTheEngineIsDown() {
        List<String> lines = new CopyOnWriteArrayList<>();
        Handler capture = new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                lines.add(logRecord.getMessage() + " " + Arrays.toString(logRecord.getParameters()));
            }

            @Override
            public void flush() {
                // Records are kept in memory.
            }

            @Override
            public void close() {
                // Nothing to release.
            }
        };
        Logger root = Logger.getLogger("");
        root.addHandler(capture);
        try {
            post(ARGOS, Map.of("text", SECRET_TEXT)).statusCode(200);
            raw("{\"text\":\"SENTINELLE-42").statusCode(400);
            post("wrong-SENTINELLE", Map.of("text", SECRET_TEXT)).statusCode(401);
            raw(withSchema("{\"type\":\"object\",\"SENTINELLE\":1}")).statusCode(400);
            FakeEngine.set("status", "500");
            post(ARGOS, Map.of("text", SECRET_TEXT)).statusCode(503);
            FakeEngine.set("cloud", "{}");
            post(ARGOS, Map.of("text", SECRET_TEXT)).statusCode(503);
        } finally {
            root.removeHandler(capture);
        }
        String all = String.join("\n", lines);
        assertTrue(all.contains("summary client="), all);
        for (String forbidden : List.of("SENTINELLE", "test-token", "Trois faits")) {
            assertFalse(all.contains(forbidden), forbidden);
        }
    }

    @Test
    void RDY_03_RDY_04_isReadyOnceWarmedUpEvenWhenTheModelIsEvicted() throws InterruptedException {
        given().get("/health/live").then().statusCode(200);
        // The warm-up runs in the background after start-up.
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (given().get("/health/ready").statusCode() != 200 && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        given().get("/health/ready").then().statusCode(200);
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"other\"}]}");
        given().get("/health/ready").then().statusCode(200);
        given().get("/health/live").then().statusCode(200);
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void OBS_04_S2_S3_publishesTheStateOfEachOperationWithoutAnyInference() throws InterruptedException {
        PromptStrategyContractTest.awaitReadiness(200);
        for (int i = 0; i < 10; i++) {
            state(200, "ready", "ready", "ready");
        }
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"other\"}]}");
        state(200, "ready", "ready", "ready");
        FakeEngine.set("loaded", FakeEngine.LOADED);
        FakeEngine.set("tags.model", "autre:latest");
        state(200, "ready", "unavailable", "ready");
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    @Test
    void OBS_04_S4_tellsEveryOperationUnavailableWithoutAnEngineItTrusts() throws InterruptedException {
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.set("cloud", "{}");
        state(503, "unavailable", "unavailable", "unavailable");
    }

    /** The clients of the bench give the probe 5 s: an engine that answers, then stays silent, must not outlast them. */
    @Test
    void OBS_04_S5_answersTheProbeInTimeWhenTheEngineStopsAnsweringMidway() throws InterruptedException {
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.set("show.hold", "1");
        try {
            long startedAt = System.nanoTime();
            state(503, "unavailable", "unavailable", "ready");
            Duration elapsed = Duration.ofNanos(System.nanoTime() - startedAt);
            assertTrue(elapsed.compareTo(Duration.ofSeconds(5)) < 0, elapsed::toString);
        } finally {
            FakeEngine.set("show.hold", "0");
        }
    }

    /** Names the operations only: neither an application, nor a usage, nor a model. */
    private static void state(int status, String summary, String vectors, String generation) {
        given().get("/health/ready").then().statusCode(status).contentType("application/json")
                .body("$", equalTo(Map.of("summary", summary, "vectors", vectors, "generation", generation)));
    }

    private HttpRequest request(Duration timeout) {
        return HttpRequest.newBuilder(endpoint).timeout(timeout).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + ARGOS).POST(HttpRequest.BodyPublishers.ofString("{\"text\":\"a\"}")).build();
    }

    private void awaitIdle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
    }

    /** Engine answer whose content is the given JSON string fragment. */
    private static String answer(String escaped) {
        return "{\"message\":{\"content\":\"" + escaped + "\"},\"done\":true,\"done_reason\":\"stop\"}";
    }

    private static String withSchema(String schema) {
        return "{\"text\":\"a\",\"responseSchema\":" + schema + "}";
    }

    private static ValidatableResponse post(String token, Map<String, String> body) {
        return given().auth().oauth2(token).contentType("application/json").body(body).post("/v1/summaries").then();
    }

    private static ValidatableResponse raw(String body) {
        return given().auth().oauth2(ARGOS).contentType("application/json").body(body).post("/v1/summaries").then();
    }

    private static void refused(ValidatableResponse response, int status, String code) {
        response.statusCode(status).body("code", equalTo(code)).body("requestId", notNullValue());
    }
}
