package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** ENT-01: what the server refuses on the announced length alone, before it reads a token. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class BodyLimitTest {

    private static final int LIMIT = 262_144;
    /** Half of the read delay. */
    private static final Duration PATIENCE = Duration.ofSeconds(5);
    private static final long FLOOD = 64L << 20;
    private static final String MINOS = "test-token-minos-test-token-minos";

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/")
    URI server;

    @BeforeEach
    void reset() {
        FakeEngine.reset();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/summaries", "/v1/vectors"})
    void ENT_01_S1_refusesAnAnnouncedBodyAboveTheLimitWithoutReadingTheToken(String path) {
        // The announced length is exact: the client sends the whole body.
        given().contentType("application/json").body(" ".repeat(LIMIT + 1)).post(path).then().statusCode(413)
                .body("code", equalTo("TOO_LARGE")).body("requestId", notNullValue());
        assertUntouched();
    }

    @Test
    void ENT_01_S1_refusesOnTheAnnouncementBeforeAnyByteOfTheBody() throws IOException {
        try (RawConnection connection = new RawConnection(server)) {
            String answer = connection.head("/v1/vectors", null, String.valueOf(LIMIT + 1)).readUntil("}", PATIENCE);
            assertTrue(answer.startsWith("HTTP/1.1 413 "), answer);
            assertTrue(answer.contains("\"TOO_LARGE\"") && answer.contains("\"requestId\""), answer);
        }
        assertUntouched();
    }

    @Test
    void ENT_01_S1_leavesTheAnswerToAClientThatSendsItsWholeBodyFirst() throws IOException {
        String body = " ".repeat(2 << 20);
        // Repeated: an answer lost to a connection reset does not show on every call.
        for (int i = 0; i < 10; i++) {
            try (RawConnection connection = new RawConnection(server)) {
                String answer = connection.head("/v1/vectors", null, String.valueOf(body.length())).write(body).readUntil("}", PATIENCE);
                assertTrue(answer.startsWith("HTTP/1.1 413 "), answer);
                assertTrue(answer.contains("\"TOO_LARGE\"") && answer.contains("\"requestId\""), answer);
            }
        }
        assertUntouched();
    }

    @Test
    void ENT_01_S3_stopsReadingAHugeBodyLongBeforeTheReadDelay() throws Exception {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.RequestCut");
                RawConnection connection = new RawConnection(server)) {
            assertFloodIsCut(connection.head("/v1/vectors", "SENTINELLE", "100000000000"), " ".repeat(65_536));
            assertEquals(List.of("connection closed reason=BODY_TOO_LARGE"), log.lines());
        }
        assertUntouched();
    }

    @Test
    void ENT_01_S3_stopsReadingAChunkedBodyWithoutEnd() throws Exception {
        try (RawConnection connection = new RawConnection(server)) {
            connection.write("POST /v1/vectors HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Type: application/json\r\n"
                    + "Transfer-Encoding: chunked\r\n\r\n");
            assertFloodIsCut(connection, "10000\r\n" + " ".repeat(65_536) + "\r\n");
        }
        assertUntouched();
    }

    /** The bytes sent exceed the bytes read by what the sockets hold. */
    private static void assertFloodIsCut(RawConnection connection, String chunk) {
        long start = System.nanoTime();
        long sent = connection.flood(chunk.getBytes(StandardCharsets.US_ASCII), FLOOD);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);
        assertTrue(sent < FLOOD, "never closed");
        assertTrue(elapsed.compareTo(PATIENCE) < 0, "closed after " + elapsed);
    }

    @Test
    void ENT_01_S1_readsTheTokenOfABodyAtTheLimit() {
        given().contentType("application/json").body(" ".repeat(LIMIT)).post("/v1/vectors").then().statusCode(401);
        assertUntouched();
    }

    @Test
    void ENT_01_S2_acceptsAValidBatchOfExactlyTheLimit() {
        String batch = batchOf(LIMIT);
        assertEquals(LIMIT, batch.getBytes(StandardCharsets.UTF_8).length);
        given().auth().oauth2(MINOS).contentType("application/json").body(batch).post("/v1/vectors").then().statusCode(200)
                .body("vectors", hasSize(32));
        given().auth().oauth2(MINOS).contentType("application/json").body(batch + " ").post("/v1/vectors").then().statusCode(413)
                .body("code", equalTo("TOO_LARGE"));
        assertEquals(1, FakeEngine.embedCalls());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "-1", "9223372036854775808", "99999999999999999999999", "12, 12", ""})
    void refusesAnUnreadableLengthAsABadRequest(String length) throws IOException {
        try (RawConnection connection = new RawConnection(server)) {
            String answer = connection.head("/v1/vectors", null, length).readUntil("\r\n", PATIENCE);
            assertTrue(answer.startsWith("HTTP/1.1 400 "), answer);
        }
        assertUntouched();
    }

    private void assertUntouched() {
        assertEquals(0, gate.queued());
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    /** Valid batch of 32 texts that weighs {@code bytes}, two-byte characters included. */
    private static String batchOf(int bytes) {
        String text = "é".repeat(4_096);
        String start = "{\"texts\":[" + String.join(",", Collections.nCopies(31, "\"" + text + "\"")) + ",\"";
        String end = "\"]}";
        return start + "a".repeat(bytes - start.getBytes(StandardCharsets.UTF_8).length - end.length()) + end;
    }
}
