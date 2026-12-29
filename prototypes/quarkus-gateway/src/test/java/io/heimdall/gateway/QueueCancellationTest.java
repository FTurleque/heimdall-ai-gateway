package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Departure of the callers of a full queue, through the HTTP contract.
 *
 * <p>The engine and the admission bounds outlast the time limit of the test: a place freed in time was freed by a
 * departure, never by an answer or an expired wait.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(QueueCancellationTest.Patient.class)
@Timeout(30)
class QueueCancellationTest {

    private static final String TOKEN = "test-token-argos-test-token-argos";
    private static final String BODY = "{\"text\":\"a\"}";

    /** Bounds beyond the time limit of the test. */
    public static class Patient implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.admission.max-wait", "60s", "heimdall.admission.max-total", "120s");
        }
    }

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/v1/summaries")
    URI endpoint;

    @BeforeEach
    void slowEngineOnceTheModelIsWarm() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot: it must be over before the queue is counted.
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.set("delay", "60000");
    }

    @Test
    void keepsOneRunningAndFourWaitingThenEmptiesTheQueueWhenCallersLeave() throws InterruptedException {
        HttpClient client = HttpClient.newHttpClient();
        try {
            CompletableFuture<HttpResponse<String>> running = send(client);
            // The running request checks the engine before asking it: leaving earlier would stop it before inference.
            while (FakeEngine.calls() < 1 && !running.isDone()) {
                Thread.sleep(2);
            }
            assertEquals(1, FakeEngine.calls());
            List<CompletableFuture<HttpResponse<String>>> waiting = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                waiting.add(send(client));
            }
            awaitQueued(4);
            assertEquals(1, gate.active());
            given().auth().oauth2(TOKEN).contentType("application/json").body(BODY).post("/v1/summaries").then()
                    .statusCode(429).body("code", equalTo("BUSY")).body("requestId", notNullValue());
            // The running request leaves last: a freed slot goes to the next caller, still connected, who may then
            // reach the engine before leaving.
            waiting.forEach(call -> call.cancel(true));
            awaitQueued(0);
            assertEquals(1, gate.active());
            running.cancel(true);
            while (gate.active() > 0) {
                Thread.sleep(2);
            }
        } finally {
            client.shutdownNow();
        }
        assertEquals(0, gate.queued());
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void OBS_01_S3_countsAWaitingRequestWhoseClientLeavesOnceApartFromAnyOther() throws IOException, InterruptedException {
        PublishedMetrics before = PublishedMetrics.read();
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.SummaryResource");
                AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(5))) {
            try (RawConnection client = new RawConnection(endpoint)) {
                client.head("/v1/summaries", TOKEN, String.valueOf(BODY.length())).write(BODY);
                awaitQueued(1);
            }
            awaitQueued(0);
            while (log.lines().isEmpty()) {
                Thread.sleep(2);
            }
            PublishedMetrics after = PublishedMetrics.read();
            assertEquals(Map.of("argos summary CANCELLED", 1), after.requestsSince(before));
            assertEquals(0, after.admittedSince(before, "argos summary"));
            PublishedMetrics.assertAgree(before, log.lines());
        }
        assertEquals(0, FakeEngine.calls());
    }

    private CompletableFuture<HttpResponse<String>> send(HttpClient client) {
        return client.sendAsync(HttpRequest.newBuilder(endpoint).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + TOKEN).POST(HttpRequest.BodyPublishers.ofString(BODY)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private void awaitQueued(int expected) throws InterruptedException {
        while (gate.queued() != expected) {
            Thread.sleep(2);
        }
    }
}
