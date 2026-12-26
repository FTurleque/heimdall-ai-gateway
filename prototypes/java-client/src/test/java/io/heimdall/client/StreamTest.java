package io.heimdall.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A stream gives an output only once the gateway said that it is complete. */
@Timeout(60)
class StreamTest {

    private static final GenerationRequest REQUEST = GenerationRequest.ofText("approfondir", "Bonjour.");
    private static final String FIRST = "event: fragment\ndata: {\"text\":\"Été \"}\n\n";
    private static final String SECOND = "event: fragment\ndata: {\"text\":\"doux.\"}\n\n";
    private static final String DONE = "event: done\ndata: {\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\"}\n\n";

    private final List<String> fragments = new ArrayList<>();
    private TrialGateway gateway;

    @BeforeEach
    void start() throws IOException {
        gateway = new TrialGateway();
    }

    @AfterEach
    void stop() throws IOException {
        gateway.close();
    }

    private TextAnswer stream() throws InterruptedException {
        return gateway.client().build().stream(REQUEST, fragments::add);
    }

    @Test
    void asksForEventsAndGivesTheWholeOutput() throws InterruptedException {
        gateway.then(TrialGateway.events(FIRST, SECOND, DONE));
        assertEquals("Été doux.", stream().text());
        assertEquals(List.of("Été ", "doux."), fragments);
        assertEquals("text/event-stream", gateway.requests().getFirst().headers().get("accept"));
    }

    @Test
    void readsEventsCutAtAnyByte() throws InterruptedException {
        String events = FIRST + SECOND + DONE;
        byte[] bytes = events.getBytes(StandardCharsets.UTF_8);
        gateway.then(out -> {
            out.write((TrialGateway.head(200, "text/event-stream") + "Content-Length: " + bytes.length + "\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            for (byte one : bytes) {
                out.write(one);
                out.flush();
            }
            return true;
        });
        assertEquals("Été doux.", stream().text());
    }

    @Test
    void readsTheOtherFormsOfTheEventFormat() throws InterruptedException {
        gateway.then(TrialGateway.events(": commentaire\n\n", "event:fragment\r\nid: 1\r\nretry\r\ndata:{\"text\":\r\ndata: \"Texte.\"}\r\n\r\n",
                "event: autre\ndata: {}\n\n", "data: sans nom\n\n", DONE));
        assertEquals("Texte.", stream().text());
        assertEquals(List.of("Texte."), fragments);
    }

    @Test
    void namesTheProfileThatServedTheStream() throws InterruptedException {
        gateway.then(TrialGateway.whole(200, "text/event-stream", FIRST + DONE, "Heimdall-Profile: profil-synthetique@0.1.0"))
                .then(TrialGateway.whole(200, "text/event-stream", FIRST + DONE, "Heimdall-Profile: sans version"));
        assertEquals(Optional.of("profil-synthetique@0.1.0"), stream().profile());
        assertEquals(Optional.empty(), stream().profile());
    }

    @Test
    void saysTheCodeOfAStreamThatEndsInError() {
        gateway.then(TrialGateway.events(FIRST, "event: error\ndata: {\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"code\":\"TIMEOUT\"}\n\n"));
        assertEquals(ErrorCode.TIMEOUT, assertThrows(HeimdallRefusal.class, this::stream).code());
        assertEquals(1, gateway.requests().size());
    }

    @Test
    void readsARefusalThatPrecedesTheFirstFragment() {
        gateway.then(TrialGateway.json(429, "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"code\":\"BUSY\"}"));
        assertEquals(ErrorCode.BUSY, assertThrows(HeimdallRefusal.class, this::stream).code());
        assertEquals(List.of(), fragments);
    }

    @Test
    void takesAStreamClosedWithoutItsFinalEventAsIncomplete() {
        gateway.then(TrialGateway.events(FIRST)).then(TrialGateway.events(FIRST, DONE.stripTrailing() + "\n"));
        assertEquals(UnknownOutcome.UNFINISHED, assertThrows(UnknownOutcome.class, this::stream).getMessage());
        assertEquals(UnknownOutcome.UNFINISHED, assertThrows(UnknownOutcome.class, this::stream).getMessage());
        assertEquals(2, gateway.requests().size());
    }

    @Test
    void takesABrokenStreamAsAnUnknownOutcome() {
        gateway.then(TrialGateway.raw(TrialGateway.chunked(FIRST)));
        assertEquals(UnknownOutcome.BROKEN, assertThrows(UnknownOutcome.class, this::stream).getMessage());
        assertEquals(1, gateway.requests().size());
    }

    /** The deadline covers the whole stream, not the time between two fragments. */
    @Test
    void leavesASilentStreamAtItsDeadline() throws InterruptedException {
        gateway.then(gateway.silence(TrialGateway.chunked(FIRST)));
        HeimdallClient client = gateway.client().usageDeadline("approfondir", Duration.ofMillis(1200)).margin(Duration.ofMillis(300)).build();
        assertEquals(UnknownOutcome.LATE, assertThrows(UnknownOutcome.class, () -> client.stream(REQUEST, fragments::add)).getMessage());
        assertEquals(List.of("Été "), fragments);
        gateway.awaitDeparture();
    }

    @Test
    void leavesWhenTheApplicationFails() throws InterruptedException {
        gateway.then(gateway.silence(TrialGateway.chunked(FIRST)));
        IllegalStateException failure = new IllegalStateException("application");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> gateway.client().build().stream(REQUEST, fragment -> {
            throw failure;
        })));
        gateway.awaitDeparture();
    }

    @ParameterizedTest
    @ValueSource(strings = {"event: fragment\ndata: BALISE\n\n", "event: fragment\ndata: {}\n\n", "event: done\ndata: {}\n\n",
            "event: error\ndata: {\"code\":\"BALISE\"}\n\n", "event: error\ndata:\n\n"})
    void refusesAnEventOutsideTheContract(String event) {
        gateway.then(TrialGateway.events(event));
        assertEquals("The answer does not follow the contract (HTTP 200)", assertThrows(UnexpectedAnswer.class, this::stream).getMessage());
    }

    @Test
    void refusesAWholeAnswerInPlaceOfEvents() {
        gateway.then(TrialGateway.json(200, "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"text\":\"Texte.\"}"));
        assertThrows(UnexpectedAnswer.class, this::stream);
    }

    /** Each fragment leaves once the former one is read, so that the bound has several pieces to add up. */
    @Test
    void boundsTheSumOfThePieces() {
        Semaphore read = new Semaphore(1);
        gateway.then(out -> {
            out.write(TrialGateway.chunked().getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < 5; i++) {
                read.acquire();
                out.write((Integer.toHexString(SECOND.length()) + "\r\n" + SECOND + "\r\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            return false;
        });
        HeimdallClient client = gateway.client().maxAnswerBytes(3 * SECOND.length()).build();
        assertThrows(UnexpectedAnswer.class, () -> client.stream(REQUEST, fragment -> {
            fragments.add(fragment);
            read.release();
        }));
        assertEquals(3, fragments.size());
    }

    @Test
    void boundsAStreamAsAnyAnswer() {
        gateway.then(TrialGateway.events(FIRST, SECOND, DONE));
        HeimdallClient client = gateway.client().maxAnswerBytes(FIRST.length() + 2).build();
        assertThrows(UnexpectedAnswer.class, () -> client.stream(REQUEST, fragments::add));
    }
}
