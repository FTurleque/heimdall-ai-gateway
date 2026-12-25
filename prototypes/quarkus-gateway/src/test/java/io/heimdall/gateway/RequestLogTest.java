package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.function.IntSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Exact lines each operation writes for a request: one per outcome, under the category of its resource. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class RequestLogTest {

    private static final String ARGOS = "test-token-argos";
    private static final String ARGOS_NEXT = "test-token-argos-next";
    private static final String MINOS = "test-token-minos";
    private static final String PROFILE = "profile=approved-model version=base strategy=INJECTED";

    @TestHTTPResource("/")
    URI root;

    @BeforeEach
    void resetOnceTheModelIsWarm() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot, which a request waits for a short time only.
        PromptStrategyContractTest.awaitReadiness(200);
    }

    @Test
    void writesOneLinePerSummary() throws IOException, InterruptedException {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.SummaryResource")) {
            post("/v1/summaries", ARGOS, "{\"text\":\"a\"}", 200);
            post("/v1/summaries", "wrong", "{\"text\":\"a\"}", 401);
            post("/v1/summaries", MINOS, "{\"text\":\"a\"}", 403);
            post("/v1/summaries", ARGOS, "{", 400);
            post("/v1/summaries", ARGOS, "{\"text\":\"" + "a".repeat(66_000) + "\"}", 413);
            FakeEngine.set("delay", "1400");
            leave("/v1/summaries", ARGOS, "{\"text\":\"a\"}", FakeEngine::calls);
            assertEquals(List.of("summary client=argos token=current " + PROFILE + " outcome=OK queued_ms=# engine_ms=#",
                    "summary client=unknown " + PROFILE + " outcome=UNAUTHENTICATED",
                    "summary client=minos token=current " + PROFILE + " outcome=FORBIDDEN",
                    "summary client=argos token=current " + PROFILE + " outcome=INVALID_INPUT",
                    "summary client=argos token=current " + PROFILE + " outcome=TOO_LARGE",
                    "summary client=argos token=current " + PROFILE + " outcome=CANCELLED"), await(log, 6));
        }
    }

    @Test
    void writesOneLinePerBatch() throws IOException, InterruptedException {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.VectorResource")) {
            String id = post("/v1/vectors", MINOS, "{\"texts\":[\"a\",\"b\"]}", 200);
            post("/v1/vectors", "wrong", "{\"texts\":[\"a\"]}", 401);
            post("/v1/vectors", ARGOS, "{\"texts\":[\"a\"]}", 403);
            post("/v1/vectors", MINOS, "{", 400);
            FakeEngine.set("embed.delay", "1400");
            leave("/v1/vectors", MINOS, "{\"texts\":[\"a\"]}", FakeEngine::embedCalls);
            assertEquals(List.of("vectors client=minos token=current texts=2 dimension=4 signature=" + id + " outcome=OK queued_ms=# engine_ms=#",
                    "vectors client=unknown outcome=UNAUTHENTICATED",
                    "vectors client=argos token=current outcome=FORBIDDEN",
                    "vectors client=minos token=current outcome=INVALID_INPUT",
                    "vectors client=minos token=current outcome=CANCELLED"), await(log, 5));
        }
    }

    @Test
    void JET_04_S1_writesTheRankOfTheTokenUnderTheSameAlias() throws InterruptedException {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.SummaryResource")) {
            post("/v1/summaries", ARGOS, "{\"text\":\"a\"}", 200);
            post("/v1/summaries", ARGOS_NEXT, "{\"text\":\"a\"}", 200);
            post("/v1/summaries", ARGOS_NEXT, "{", 400);
            assertEquals(List.of("summary client=argos token=current " + PROFILE + " outcome=OK queued_ms=# engine_ms=#",
                    "summary client=argos token=next " + PROFILE + " outcome=OK queued_ms=# engine_ms=#",
                    "summary client=argos token=next " + PROFILE + " outcome=INVALID_INPUT"), await(log, 3));
        }
    }

    /** Sends a request and returns the identifier of the signature, when the answer carries one. */
    private static String post(String path, String token, String body, int status) {
        return given().auth().oauth2(token).contentType("application/json").body(body).post(path).then().statusCode(status)
                .extract().path("signature.id");
    }

    /** Sends a request and closes the connection once the engine works for it: the engine answers after the departure. */
    private void leave(String path, String token, String body, IntSupplier engineCalls) throws IOException, InterruptedException {
        int before = engineCalls.getAsInt();
        try (RawConnection client = new RawConnection(root)) {
            client.head(path, token, String.valueOf(body.length())).write(body);
            while (engineCalls.getAsInt() == before) {
                Thread.sleep(5);
            }
        }
    }

    /** Lines written once {@code count} of them are there, with their durations masked; those there after a generous bound otherwise. */
    private static List<String> await(LogCapture log, int count) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (log.lines().size() < count && System.nanoTime() < deadline) {
            Thread.sleep(5);
        }
        return log.lines().stream().map(line -> line.replaceAll("_ms=\\d+", "_ms=#")).toList();
    }
}
