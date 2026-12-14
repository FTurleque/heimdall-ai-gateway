package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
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

    private static final String ARGOS = "test-token-argos";
    private static final String SECRET_TEXT = "Le dossier SENTINELLE-42 contient trois faits.";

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
                .body("requestId", notNullValue()).header("Server-Timing", notNullValue());
        assertEquals(1, FakeEngine.calls());
        assertTrue(FakeEngine.get("body").contains("\"stream\":false"));
        assertTrue(FakeEngine.get("body").contains("approved-model"));
    }

    @Test
    void refusesUnknownAndUngrantedClientsWithoutInference() {
        refused(given().contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then(), 401, "UNAUTHENTICATED");
        refused(post("wrong", Map.of("text", "a")), 401, "UNAUTHENTICATED");
        refused(post("test-token-morpheus", Map.of("text", "a")), 403, "FORBIDDEN");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void refusesInvalidBodiesWithoutInference() {
        for (String body : List.of("", "{", "[]", "{}", "{\"text\":1}", "{\"text\":\" \"}", "{\"text\":\"a\",\"model\":\"autre\"}",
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
    void rejectsIncompleteOrUnreadableAnswers() {
        List<String> answers = List.of("not json", "{}", FakeEngine.COMPLETE.replace("\"stop\"", "\"length\""),
                FakeEngine.COMPLETE.replace("true", "false"), FakeEngine.COMPLETE.replace("Trois faits conservés.", " "),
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
    void cancelledRequestFreesItsSlot() throws InterruptedException {
        FakeEngine.set("delay", "1400");
        try (HttpClient client = HttpClient.newHttpClient()) {
            assertThrows(HttpTimeoutException.class,
                    () -> client.send(request(Duration.ofMillis(200)), HttpResponse.BodyHandlers.ofString()));
        }
        long start = System.nanoTime();
        awaitIdle();
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() < 900, "slot held until the engine answered");
    }

    @Test
    void logsNeitherTextNorTokenNorSummary() {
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
    void healthSeparatesTheProcessFromTheModel() {
        given().get("/health/live").then().statusCode(200);
        given().get("/health/ready").then().statusCode(200);
        FakeEngine.set("models", "{\"models\":[{\"name\":\"other\"}]}");
        given().get("/health/ready").then().statusCode(503);
        FakeEngine.set("status", "500");
        given().get("/health/ready").then().statusCode(503);
        given().get("/health/live").then().statusCode(200);
        assertEquals(0, FakeEngine.calls());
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
