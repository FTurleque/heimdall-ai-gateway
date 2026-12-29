package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Departure of a client that reads a generation as events (DLG-07-S2), on an HTTP/1.1 connection it closes itself.
 *
 * <p>The engine stays silent and the admission bounds outlast the time limit of the test: a slot freed in time was freed
 * by the departure, never by an answer or by the deadline.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(QueueCancellationTest.Patient.class)
@Timeout(30)
class StreamDepartureTest {

    private static final String PATH = "/v1/generations";
    private static final String BODY = "{\"usage\":\"fiche\",\"instruction\":\"Consigne BALISE-CONSIGNE.\",\"messages\":"
            + "[{\"role\":\"user\",\"content\":\"Tour BALISE-TOUR.\"}]}";
    private static final String CATEGORY = "io.heimdall.gateway.rest.GenerationResource";

    @Inject
    AdmissionGate gate;

    @TestHTTPResource(PATH)
    URI endpoint;

    @BeforeEach
    void idleEngineOnceTheModelIsWarm() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot: it must be over before a test holds the slot.
        PromptStrategyContractTest.awaitReadiness(200);
        await(() -> gate.active() + gate.queued() == 0);
        FakeEngine.reset();
    }

    @AfterEach
    void releaseTheEngine() {
        FakeEngine.set("stream.hold", "0");
        FakeEngine.set("delay", "0");
    }

    @Test
    void DLG_07_S2_freesTheSlotOfAClientThatLeavesAnOpenStreamAndLogsTheCancellation() throws IOException, InterruptedException {
        FakeEngine.set("stream.hold", "1");
        try (LogCapture log = new LogCapture(CATEGORY)) {
            try (RawConnection client = new RawConnection(endpoint)) {
                // The first event came: the stream is open and the engine is silent.
                String received = client.write(request()).readUntil("\n\n", Duration.ofSeconds(15));
                assertTrue(received.startsWith("HTTP/1.1 200"), "no stream");
                assertTrue(received.matches("(?s).*event: ?fragment\\n.*"), "no fragment");
                assertEquals(1, gate.active());
            }
            long start = System.nanoTime();
            await(() -> gate.active() == 0);
            assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 10, "slot held until the engine or the deadline");
            await(() -> !log.lines().isEmpty());
            List<String> lines = List.copyOf(log.lines());
            assertEquals(1, lines.size(), lines.toString());
            assertTrue(lines.getFirst().matches(
                    "generation client=atlas token=current usage=fiche outcome=CANCELLED first_fragment_ms=\\d+ total_ms=\\d+ fragments=1"), lines.toString());
            assertEquals("1", FakeEngine.get("stream.hold"), "the engine never answered further");
        }
        assertEquals(0, gate.queued());
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void DLG_07_S2_freesTheSlotOfAClientThatLeavesBeforeTheFirstFragment() throws IOException, InterruptedException {
        FakeEngine.set("delay", "60000");
        try (LogCapture log = new LogCapture(CATEGORY)) {
            try (RawConnection client = new RawConnection(endpoint)) {
                client.write(request());
                await(() -> FakeEngine.calls() == 1);
                assertEquals(1, gate.active());
            }
            await(() -> gate.active() == 0);
            await(() -> !log.lines().isEmpty());
            assertEquals(List.of("generation client=atlas token=current usage=fiche outcome=CANCELLED"), List.copyOf(log.lines()));
        }
    }

    private String request() {
        return "POST " + PATH + " HTTP/1.1\r\nHost: " + endpoint.getHost() + ":" + endpoint.getPort() + "\r\nContent-Type: application/json\r\n"
                + "Accept: text/event-stream\r\nAuthorization: Bearer test-token-atlas-test-token-atlas\r\nContent-Length: "
                + BODY.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + BODY;
    }

    /** Bounded by the time limit of the test. */
    private static void await(Condition condition) throws InterruptedException {
        while (!condition.met()) {
            Thread.sleep(5);
        }
    }

    @FunctionalInterface
    private interface Condition {
        boolean met();
    }
}
