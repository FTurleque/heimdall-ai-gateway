package io.heimdall.client;

import java.net.http.HttpRequest.BodyPublisher;
import java.nio.ByteBuffer;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Body, possibly empty, that leaves once.
 *
 * <p>The HTTP client of the JDK sends a request again by itself when the connection closes before the first byte of the
 * answer: always for GET, and for every method under {@code jdk.httpclient.enableAllMethodRetry}. No setting of a client
 * prevents it. It asks for the length of the body each time it writes the head of a request, so a second question is a
 * second sending, and fails before a byte leaves.
 */
final class SingleSend implements BodyPublisher {

    private final BodyPublisher body;
    private final AtomicBoolean sent = new AtomicBoolean();

    SingleSend(BodyPublisher body) {
        this.body = body;
    }

    /** Whether the request may have left. */
    boolean sent() {
        return sent.get();
    }

    @Override
    public long contentLength() {
        if (sent.getAndSet(true)) {
            throw new IllegalStateException("A request is sent once");
        }
        return body.contentLength();
    }

    @Override
    public void subscribe(Flow.Subscriber<? super ByteBuffer> subscriber) {
        body.subscribe(subscriber);
    }
}
