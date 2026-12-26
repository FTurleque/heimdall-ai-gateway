package io.heimdall.client;

import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodySubscriber;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * One request and its answer, on a connection of their own, within one deadline and one size.
 *
 * <p>A kept connection may be one that the gateway just closed, and the call would then end without a known outcome:
 * {@link SingleSend} forbids another try. Closing the exchange closes the connection, which is how the gateway learns that
 * the application left.
 */
final class Exchange implements AutoCloseable {

    /** End of the answer, after its last bytes. */
    private enum End {
        COMPLETE, BROKEN
    }

    private final HttpClient client;
    private final Body body = new Body();
    private final long deadlineNanos;
    private final int maxBytes;
    private HttpResponse<Void> response;
    private int received;

    private Exchange(HttpClient client, Duration allowed, int maxBytes) {
        this.client = client;
        this.deadlineNanos = System.nanoTime() + allowed.toNanos();
        this.maxBytes = maxBytes;
    }

    /**
     * Sends a request and waits for the status of its answer.
     *
     * @param request request without its method
     * @param method GET or POST
     * @param body body of the request, empty for GET
     * @param allowed time for the whole exchange, its body included
     * @param maxBytes bound of the body
     * @throws GatewayUnreachable when no connection opens
     * @throws UnknownOutcome when the connection breaks or no status comes in time
     * @throws InterruptedException when the caller is interrupted; before the call, nothing is sent
     */
    static Exchange open(HttpRequest.Builder request, String method, HttpRequest.BodyPublisher body, Duration connectTimeout,
            Duration allowed, int maxBytes) throws InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER).proxy(HttpClient.Builder.NO_PROXY).build();
        Exchange exchange = new Exchange(client, allowed, maxBytes);
        boolean opened = false;
        try {
            SingleSend once = new SingleSend(body);
            exchange.send(request.method(method, once).build(), once);
            opened = true;
            return exchange;
        } finally {
            if (!opened) {
                exchange.close();
            }
        }
    }

    private void send(HttpRequest request, SingleSend once) throws InterruptedException {
        CompletableFuture<HttpResponse<Void>> answer = client.sendAsync(request, info -> body);
        try {
            response = answer.get(remainingNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            throw new UnknownOutcome(UnknownOutcome.LATE);
        } catch (ExecutionException e) {
            // A connection may also fail to open for the second try of the JDK, after the request left.
            throw once.sent() ? new UnknownOutcome(UnknownOutcome.BROKEN) : new GatewayUnreachable();
        }
    }

    int status() {
        return response.statusCode();
    }

    Optional<String> header(String name) {
        return response.headers().firstValue(name);
    }

    /**
     * Waits for the next bytes of the body.
     *
     * @return the bytes, or {@code null} once the body is complete
     * @throws UnknownOutcome when the connection breaks or the time runs out
     * @throws UnexpectedAnswer when the body exceeds its bound
     */
    byte[] next() throws InterruptedException {
        Object event = body.events.poll(remainingNanos(), TimeUnit.NANOSECONDS);
        if (event == null) {
            throw new UnknownOutcome(UnknownOutcome.LATE);
        }
        if (event == End.BROKEN) {
            throw new UnknownOutcome(UnknownOutcome.BROKEN);
        }
        if (event == End.COMPLETE) {
            return null;
        }
        byte[] bytes = (byte[]) event;
        if (bytes.length > maxBytes - received) {
            throw new UnexpectedAnswer(status());
        }
        received += bytes.length;
        body.subscription.request(1);
        return bytes;
    }

    /** Whole body, once complete. */
    byte[] whole() throws InterruptedException {
        ByteArrayOutputStream whole = new ByteArrayOutputStream();
        for (byte[] bytes = next(); bytes != null; bytes = next()) {
            whole.writeBytes(bytes);
        }
        return whole.toByteArray();
    }

    @Override
    public void close() {
        client.shutdownNow();
    }

    private long remainingNanos() {
        return deadlineNanos - System.nanoTime();
    }

    /** Hands over the bytes as they come, one batch at a time: the next one is asked for once the last is taken. */
    private static final class Body implements BodySubscriber<Void> {

        private final BlockingQueue<Object> events = new LinkedBlockingQueue<>();
        private volatile Flow.Subscription subscription;

        /** The body is read through {@link Exchange#next}: the exchange opens as soon as the status came. */
        @Override
        public CompletionStage<Void> getBody() {
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onSubscribe(Flow.Subscription granted) {
            subscription = granted;
            granted.request(1);
        }

        @Override
        public void onNext(List<ByteBuffer> buffers) {
            byte[] bytes = new byte[buffers.stream().mapToInt(ByteBuffer::remaining).sum()];
            int position = 0;
            for (ByteBuffer buffer : buffers) {
                int length = buffer.remaining();
                buffer.get(bytes, position, length);
                position += length;
            }
            events.add(bytes);
        }

        @Override
        public void onError(Throwable failure) {
            events.add(End.BROKEN);
        }

        @Override
        public void onComplete() {
            events.add(End.COMPLETE);
        }
    }
}
