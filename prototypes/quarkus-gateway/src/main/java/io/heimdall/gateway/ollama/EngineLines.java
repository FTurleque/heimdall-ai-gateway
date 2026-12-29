package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.ByteArrayOutputStream;
import java.net.http.HttpResponse.BodySubscriber;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Lines of an engine answer that arrives piece by piece, read one at a time within a deadline. Closing it abandons the
 * answer and its connection.
 */
final class EngineLines implements BodySubscriber<Void>, AutoCloseable {

    /** What ends the lines. */
    private enum End {
        COMPLETE, BROKEN, TOO_LARGE
    }

    /** Lines in their order, then one {@link End}. Bounded by {@link #limit}. */
    private final BlockingQueue<Object> events = new LinkedBlockingQueue<>();
    private final ByteArrayOutputStream line = new ByteArrayOutputStream();
    private final int limit;
    private Flow.Subscription subscription;
    private long received;
    private boolean closed;
    private boolean ended;

    /** @param limit bound of the whole answer, in bytes */
    EngineLines(int limit) {
        this.limit = limit;
    }

    /** The body is read through {@link #next}: the exchange completes as soon as the engine sent its status. */
    @Override
    public CompletionStage<Void> getBody() {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public synchronized void onSubscribe(Flow.Subscription granted) {
        subscription = granted;
        if (closed) {
            granted.cancel();
        } else {
            granted.request(1);
        }
    }

    @Override
    public synchronized void onNext(List<ByteBuffer> buffers) {
        if (ended) {
            return;
        }
        for (ByteBuffer buffer : buffers) {
            received += buffer.remaining();
            if (received > limit) {
                end(End.TOO_LARGE);
                subscription.cancel();
                return;
            }
            split(buffer);
        }
        subscription.request(1);
    }

    @Override
    public synchronized void onError(Throwable failure) {
        end(End.BROKEN);
    }

    @Override
    public synchronized void onComplete() {
        if (line.size() > 0) {
            emitLine();
        }
        end(End.COMPLETE);
    }

    /**
     * Waits for the next line.
     *
     * @return the line without its end, or {@code null} once the engine closed its answer
     * @throws GatewayFailure TIMEOUT when no line comes in time, UNAVAILABLE for a broken answer, BAD_RESPONSE for an
     *         answer above the bound
     * @throws InterruptedException when the caller is cancelled
     */
    String next(Duration remaining) throws InterruptedException {
        Object event = events.poll(TimeUnit.NANOSECONDS.convert(remaining), TimeUnit.NANOSECONDS);
        if (event instanceof String text) {
            return text;
        }
        if (event == null) {
            throw new GatewayFailure(Code.TIMEOUT);
        }
        // The end stays readable: a later call meets it again.
        events.add(event);
        return switch ((End) event) {
            case COMPLETE -> null;
            case BROKEN -> throw new GatewayFailure(Code.UNAVAILABLE);
            case TOO_LARGE -> throw new GatewayFailure(Code.BAD_RESPONSE);
        };
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (subscription != null) {
            subscription.cancel();
        }
    }

    private void split(ByteBuffer buffer) {
        while (buffer.hasRemaining()) {
            byte next = buffer.get();
            if (next == '\n') {
                emitLine();
            } else {
                line.write(next);
            }
        }
    }

    private void emitLine() {
        events.add(line.toString(StandardCharsets.UTF_8));
        line.reset();
    }

    private void end(End end) {
        if (!ended) {
            ended = true;
            events.add(end);
        }
    }
}
