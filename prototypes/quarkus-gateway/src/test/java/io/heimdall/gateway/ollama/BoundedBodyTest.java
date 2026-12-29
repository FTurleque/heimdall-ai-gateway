package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Flow;
import org.junit.jupiter.api.Test;

/** Whole answers of the engine: one above its limit is abandoned with its connection. */
class BoundedBodyTest {

    private final List<String> events = new ArrayList<>();
    private final BoundedBody body = new BoundedBody(4);

    BoundedBodyTest() {
        body.onSubscribe(new Flow.Subscription() {
            @Override
            public void request(long count) {
                // The whole answer is asked at once.
            }

            @Override
            public void cancel() {
                events.add("cancel");
            }
        });
    }

    @Test
    void gathersAnAnswerUpToTheLimit() {
        body.onNext(List.of(bytes(1, 2), bytes(3)));
        body.onNext(List.of(bytes(4)));
        body.onComplete();
        assertArrayEquals(new byte[] {1, 2, 3, 4}, content().join());
        assertEquals(List.of(), events);
    }

    @Test
    void abandonsAnAnswerThatExceedsTheLimitInSeveralPieces() {
        body.onNext(List.of(bytes(1, 2, 3)));
        assertFalse(content().isDone());
        body.onNext(List.of(bytes(4), bytes(5)));
        assertEquals(BoundedBody.TOO_LARGE, failure());
        body.onNext(List.of(bytes(6)));
        body.onError(new IOException("later"));
        body.onComplete();
        assertEquals(List.of("cancel"), events, "what follows the refusal is ignored");
        assertEquals(BoundedBody.TOO_LARGE, failure());
    }

    @Test
    void reportsABrokenAnswer() {
        body.onError(new IOException("closed"));
        assertEquals("closed", failure());
    }

    private CompletableFuture<byte[]> content() {
        return body.getBody().toCompletableFuture();
    }

    private String failure() {
        return assertThrows(CompletionException.class, () -> content().join()).getCause().getMessage();
    }

    private static ByteBuffer bytes(int... values) {
        ByteBuffer buffer = ByteBuffer.allocate(values.length);
        for (int value : values) {
            buffer.put((byte) value);
        }
        return buffer.flip();
    }
}
