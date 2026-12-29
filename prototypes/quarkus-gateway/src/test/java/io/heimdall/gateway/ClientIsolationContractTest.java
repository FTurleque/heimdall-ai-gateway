package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Several applications on one engine, through the HTTP contract.
 *
 * <p>The quotas last as long as the server: each test has its own applications. The admission bounds outlast the time
 * limit of the test, so that no refusal comes from an expired wait.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(ClientIsolationContractTest.Applications.class)
@Timeout(60)
class ClientIsolationContractTest {

    private static final String SUMMARIES = "/v1/summaries";
    private static final String VECTORS = "/v1/vectors";
    private static final String RETRY_AFTER = "Retry-After";

    /** Fictitious applications, each with the share its test needs. */
    public static class Applications implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            Map<String, String> settings = new HashMap<>(Map.of("heimdall.admission.max-wait", "60s", "heimdall.admission.max-total", "120s"));
            settings.putAll(application("epuisee", "summary", "2"));
            settings.putAll(application("relevee", "summary,vectors", "2"));
            settings.put("heimdall.clients.relevee.next-token", token("relevee-next"));
            settings.putAll(application("mixte", "summary,vectors", "1"));
            settings.putAll(application("commune", "vectors", null));
            settings.putAll(application("reguliere", "vectors", null));
            settings.putAll(application("bavarde", "summary", "6"));
            settings.putAll(application("occasionnelle", "vectors", null));
            return settings;
        }

        private static Map<String, String> application(String alias, String operations, String quota) {
            String prefix = "heimdall.clients." + alias;
            Map<String, String> settings = new HashMap<>(Map.of(prefix + ".token", token(alias), prefix + ".operations", operations));
            if (quota != null) {
                settings.put(prefix + ".hourly-quota", quota);
            }
            return settings;
        }
    }

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/")
    URI root;

    @BeforeEach
    void reset() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot: it must be over before the queues are counted.
        PromptStrategyContractTest.awaitReadiness(200);
    }

    @Test
    void T07_refusesTheExhaustedApplicationWithoutInferenceAndServesTheOther() {
        post(SUMMARIES, "epuisee").statusCode(200);
        post(SUMMARIES, "epuisee").statusCode(200);
        FakeEngine.reset();
        List<String> lines = PromptStrategyContractTest.capture(() -> refused(post(SUMMARIES, "epuisee"), "QUOTA_EXHAUSTED"));
        assertEquals(1, lines.stream().filter(line -> line.startsWith("summary client=epuisee ")
                && line.endsWith("outcome=QUOTA_EXHAUSTED")).count(), lines.toString());
        // OBS-05-S3: the refusal of the first application leaves no trace in the answer of the other.
        post(VECTORS, "commune").statusCode(200).header(RETRY_AFTER, nullValue());
        assertEquals(1, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    @Test
    void JET_01_S2_countsOneQuotaForBothTokensOfAnApplication() {
        post(SUMMARIES, "relevee").statusCode(200);
        post(SUMMARIES, "relevee-next").statusCode(200);
        FakeEngine.reset();
        refused(post(SUMMARIES, "relevee-next"), "QUOTA_EXHAUSTED");
        refused(post(VECTORS, "relevee-next"), "QUOTA_EXHAUSTED");
        refused(post(SUMMARIES, "relevee"), "QUOTA_EXHAUSTED");
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    @Test
    void VEC_09_S3_refusesABatchOnceTheSummariesUsedTheQuota() {
        post(SUMMARIES, "mixte").statusCode(200);
        refused(post(VECTORS, "mixte"), "QUOTA_EXHAUSTED");
        assertEquals(0, FakeEngine.embedCalls());
    }

    @Test
    void ISO_01_S1_admitsSixHundredRequestsAnHourWithTheShippedQuota() {
        for (int i = 0; i < 600; i++) {
            post(VECTORS, "reguliere").statusCode(200);
        }
        refused(post(VECTORS, "reguliere"), "QUOTA_EXHAUSTED");
        assertEquals(600, FakeEngine.embedCalls());
    }

    @Test
    void ISO_03_S1_aFullQueueRefusesItsApplicationOnlyThenServesTheOtherNext() throws InterruptedException {
        FakeEngine.set("delay", "60000");
        HttpClient client = HttpClient.newHttpClient();
        try {
            CompletableFuture<HttpResponse<String>> running = send(client, SUMMARIES, "bavarde");
            while (FakeEngine.calls() < 1 && !running.isDone()) {
                Thread.sleep(2);
            }
            List<CompletableFuture<HttpResponse<String>>> waiting = new ArrayList<>();
            for (int count = 1; count <= 4; count++) {
                waiting.add(send(client, SUMMARIES, "bavarde"));
                awaitQueued(count);
            }
            refused(post(SUMMARIES, "bavarde"), "BUSY");
            CompletableFuture<HttpResponse<String>> occasional = send(client, VECTORS, "occasionnelle");
            awaitQueued(5);
            // The two refusals used nothing: one request is left of the six of the quota.
            refused(post(SUMMARIES, "bavarde"), "BUSY");
            assertEquals(1, FakeEngine.calls());
            assertEquals(0, FakeEngine.embedCalls());
            running.cancel(true);
            assertEquals(200, occasional.join().statusCode());
            // The turn of the first application comes next: its first waiting request reaches the engine.
            while (FakeEngine.calls() < 2) {
                Thread.sleep(2);
            }
            awaitQueued(3);
            waiting.add(send(client, SUMMARIES, "bavarde"));
            awaitQueued(4);
            refused(post(SUMMARIES, "bavarde"), "QUOTA_EXHAUSTED");
            waiting.reversed().forEach(call -> call.cancel(true));
            while (gate.active() + gate.queued() > 0) {
                Thread.sleep(2);
            }
        } finally {
            client.shutdownNow();
        }
    }

    private static String token(String alias) {
        return "test-token-" + alias + "-test-token-" + alias;
    }

    private static String body(String path) {
        return path.equals(SUMMARIES) ? "{\"text\":\"a\"}" : "{\"texts\":[\"a\"]}";
    }

    private static ValidatableResponse post(String path, String alias) {
        return given().auth().oauth2(token(alias)).contentType("application/json").body(body(path)).post(path).then();
    }

    /**
     * The body holds the code and the identifier only: nothing tells the state of another application (ISO-04). The delay
     * goes with an exhausted quota only, whose hour opened during the test (OBS-05).
     */
    private static void refused(ValidatableResponse response, String code) {
        String delay = response.extract().header(RETRY_AFTER);
        if ("QUOTA_EXHAUSTED".equals(code)) {
            int seconds = Integer.parseInt(delay);
            assertTrue(seconds > 3_500 && seconds <= 3_600, delay);
        } else {
            assertNull(delay);
        }
        response.statusCode(429).body("code", equalTo(code)).body("requestId", notNullValue()).body("$", aMapWithSize(2));
    }

    private CompletableFuture<HttpResponse<String>> send(HttpClient client, String path, String alias) {
        return client.sendAsync(HttpRequest.newBuilder(root.resolve(path)).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token(alias)).POST(HttpRequest.BodyPublishers.ofString(body(path))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private void awaitQueued(int expected) throws InterruptedException {
        while (gate.queued() != expected) {
            Thread.sleep(2);
        }
    }
}
