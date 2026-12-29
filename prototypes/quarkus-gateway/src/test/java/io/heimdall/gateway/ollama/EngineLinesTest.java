package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Flow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Lines of an engine answer: their bound counts every byte received, line ends included. No connection is involved. */
@Timeout(10)
class EngineLinesTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    /** Two lines of four letters with their ends. */
    private static final int BOUND = 10;

    /** What the lines ask of the connection. */
    private static final class Connection implements Flow.Subscription {
        private long requested;
        private boolean cancelled;

        @Override
        public void request(long count) {
            requested += count;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }
    }

    private final Connection connection = new Connection();

    @Test
    void readsAnAnswerOfExactlyTheBoundWithItsLineEnds() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        receive(lines, "abcd\n", "efgh\n");
        lines.onComplete();
        assertEquals("abcd", lines.next(ENOUGH));
        assertEquals("efgh", lines.next(ENOUGH));
        assertNull(lines.next(ENOUGH));
        assertFalse(connection.cancelled);
    }

    @Test
    void refusesOneMoreByteSpreadOverSeveralLines() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        // No line is above the bound, and the byte in excess is a line end.
        receive(lines, "abcd\n", "efgh\n", "\n");
        assertEquals("abcd", lines.next(ENOUGH));
        assertEquals("efgh", lines.next(ENOUGH));
        assertEquals(Code.BAD_RESPONSE, failure(lines));
        assertTrue(connection.cancelled, "the rest of the answer is abandoned");
    }

    @Test
    void refusesOneMoreByteAmongBuffersReceivedTogether() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        lines.onNext(List.of(bytes("abcd\n"), bytes("efgh\n"), bytes("i"), bytes("j\n")));
        assertEquals("abcd", lines.next(ENOUGH));
        assertEquals("efgh", lines.next(ENOUGH));
        assertEquals(Code.BAD_RESPONSE, failure(lines));
        assertEquals(1, connection.requested, "nothing more is asked of an abandoned answer");
    }

    @Test
    void setsNoBoundToOneLine() throws InterruptedException {
        String longest = "a".repeat(100_000);
        EngineLines lines = opened(longest.length());
        receive(lines, longest);
        lines.onComplete();
        assertEquals(longest, lines.next(ENOUGH));
        assertNull(lines.next(ENOUGH));
    }

    @Test
    void ignoresWhatFollowsARefusal() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        receive(lines, "abcdefghijk", "a\n");
        lines.onComplete();
        assertEquals(Code.BAD_RESPONSE, failure(lines));
        assertEquals(Code.BAD_RESPONSE, failure(lines), "the end stays readable");
    }

    @Test
    void joinsTheBytesOfALineReceivedInPieces() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        byte[] accent = "é\n".getBytes(StandardCharsets.UTF_8);
        lines.onNext(List.of(ByteBuffer.wrap(accent, 0, 1)));
        lines.onNext(List.of(ByteBuffer.wrap(accent, 1, 2)));
        assertEquals("é", lines.next(ENOUGH));
        assertEquals(3, connection.requested, "one piece asked at the opening, then one after each piece");
    }

    @Test
    void endsWithTheLastLineEvenWithoutItsEnd() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        receive(lines, "ab\n", "cd");
        lines.onComplete();
        assertEquals("ab", lines.next(ENOUGH));
        assertEquals("cd", lines.next(ENOUGH));
        assertNull(lines.next(ENOUGH));
        assertNull(lines.next(ENOUGH), "the end stays readable");
    }

    @Test
    void tellsABrokenAnswerFromASilentOne() throws InterruptedException {
        EngineLines lines = opened(BOUND);
        receive(lines, "ab\n");
        assertEquals("ab", lines.next(ENOUGH));
        assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> lines.next(Duration.ofMillis(20))).code());
        lines.onError(new IOException("closed"));
        assertEquals(Code.UNAVAILABLE, failure(lines));
    }

    @Test
    void abandonsTheConnectionOnceClosed() {
        EngineLines lines = opened(BOUND);
        assertFalse(connection.cancelled);
        lines.close();
        assertTrue(connection.cancelled);
    }

    @Test
    void abandonsAConnectionThatOpensOnceClosed() {
        EngineLines lines = new EngineLines(BOUND);
        lines.close();
        lines.onSubscribe(connection);
        assertTrue(connection.cancelled);
        assertEquals(0, connection.requested);
    }

    private EngineLines opened(int bound) {
        EngineLines lines = new EngineLines(bound);
        lines.onSubscribe(connection);
        return lines;
    }

    private static void receive(EngineLines lines, String... pieces) {
        Arrays.stream(pieces).forEach(piece -> lines.onNext(List.of(bytes(piece))));
    }

    private static Code failure(EngineLines lines) {
        return assertThrows(GatewayFailure.class, () -> lines.next(ENOUGH)).code();
    }

    private static ByteBuffer bytes(String text) {
        return ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
    }
}
