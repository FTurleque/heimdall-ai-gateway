package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.SocketException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** ENT-02: how long a client can take to send its request, with delays shortened for the tests. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(SlowClientTest.ShortDelays.class)
@Timeout(30)
class SlowClientTest {

    /** Delay of the tests below, shorter than the inference one of them waits for. */
    private static final Duration BODY_TIMEOUT = Duration.ofMillis(500);
    private static final Duration READ_TIMEOUT = Duration.ofMillis(1_200);
    /** Leaves a simulated inference more than a second beyond its own duration. */
    private static final Duration TOTAL_TIMEOUT = Duration.ofMillis(2_700);
    private static final Duration IDLE_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration PATIENCE = Duration.ofSeconds(8);
    private static final String ARGOS = "test-token-argos-test-token-argos";

    /** Same mechanisms as in production, with shorter values. */
    public static class ShortDelays implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.admission.body-timeout", BODY_TIMEOUT.toMillis() + "ms",
                    "heimdall.admission.max-total", TOTAL_TIMEOUT.toMillis() + "ms",
                    "quarkus.http.read-timeout", READ_TIMEOUT.toMillis() + "ms",
                    "quarkus.http.idle-timeout", IDLE_TIMEOUT.toMillis() + "ms");
        }
    }

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/")
    URI server;

    @BeforeEach
    void reset() {
        FakeEngine.reset();
    }

    @ParameterizedTest
    @CsvSource({"/v1/summaries, test-token-argos-test-token-argos", "/v1/vectors, test-token-minos-test-token-minos", "/v1/vectors,"})
    void ENT_02_S1_closesTheConnectionOfAnInterruptedBody(String path, String token) throws IOException {
        long start = System.nanoTime();
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.RequestCut");
                RawConnection connection = new RawConnection(server)) {
            connection.head(path, token, "100").write("{").readUntilClosed(PATIENCE);
            assertClosedAfter(start, BODY_TIMEOUT);
            assertEquals(List.of("connection closed reason=BODY_TIMEOUT"), log.lines());
        }
        assertUntouched();
    }

    @Test
    void ENT_02_closesTheConnectionOfABodySentByteByByte() throws Exception {
        long start = System.nanoTime();
        try (RawConnection connection = new RawConnection(server)) {
            connection.head("/v1/summaries", ARGOS, "1000");
            // Never silent as long as the read delay: only a delay over the whole body ends this request.
            for (int sent = 0; sent < 50; sent++) {
                connection.write(" ");
                Thread.sleep(100);
            }
            connection.readUntilClosed(PATIENCE);
        } catch (SocketException closed) {
            // The server closed the connection while the client was still sending.
        }
        assertClosedAfter(start, BODY_TIMEOUT);
        assertUntouched();
    }

    @Test
    void ENT_02_closesTheConnectionOfARefusedBodyThatNeverEnds() throws IOException {
        long start = System.nanoTime();
        try (RawConnection connection = new RawConnection(server)) {
            String answer = connection.head("/v1/vectors", null, "262145").write("{").readUntilClosed(PATIENCE);
            assertTrue(answer.startsWith("HTTP/1.1 413 "), answer);
        }
        assertClosedAfter(start, BODY_TIMEOUT);
    }

    @Test
    void ENT_02_closesASilentConnectionAfterTheIdleDelay() throws IOException {
        long start = System.nanoTime();
        try (RawConnection connection = new RawConnection(server)) {
            connection.write("POST /v1/summaries HTTP/1.1\r\nHost:").readUntilClosed(PATIENCE);
        }
        assertClosedAfter(start, IDLE_TIMEOUT);
    }

    @Test
    void ENT_02_S2_answersAnotherClientWhileABodyIsPending() throws IOException {
        try (RawConnection slow = new RawConnection(server)) {
            slow.head("/v1/summaries", ARGOS, "100").write("{");
            assertEquals(0, gate.active() + gate.queued());
            given().auth().oauth2(ARGOS).contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then()
                    .statusCode(200);
            slow.readUntilClosed(PATIENCE);
        }
    }

    @Test
    void ENT_02_doesNotCutAnInferenceLongerThanTheReadDelay() {
        FakeEngine.set("delay", String.valueOf(READ_TIMEOUT.plusMillis(200).toMillis()));
        given().auth().oauth2(ARGOS).contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then()
                .statusCode(200);
    }

    private void assertUntouched() {
        assertEquals(0, gate.active() + gate.queued());
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    private static void assertClosedAfter(long startNanos, Duration delay) {
        Duration elapsed = Duration.ofNanos(System.nanoTime() - startNanos);
        assertTrue(elapsed.compareTo(delay.minusMillis(50)) > 0, "closed after " + elapsed);
        assertTrue(elapsed.compareTo(delay.plusSeconds(1)) < 0, "closed after " + elapsed);
    }
}
