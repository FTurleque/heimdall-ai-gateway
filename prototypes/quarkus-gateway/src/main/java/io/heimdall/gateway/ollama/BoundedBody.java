package io.heimdall.gateway.ollama;

import java.io.IOException;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.BodySubscribers;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/** Collects an engine answer and abandons it once it exceeds the limit. */
final class BoundedBody implements BodySubscriber<byte[]> {

    /** Message of the failure raised for an oversized answer; the client wraps the exception. */
    static final String TOO_LARGE = "Engine answer too large";

    private final BodySubscriber<byte[]> bytes = BodySubscribers.ofByteArray();
    private final int limit;
    private Flow.Subscription subscription;
    private long received;
    private boolean abandoned;

    BoundedBody(int limit) {
        this.limit = limit;
    }

    @Override
    public CompletionStage<byte[]> getBody() {
        return bytes.getBody();
    }

    @Override
    public void onSubscribe(Flow.Subscription granted) {
        this.subscription = granted;
        bytes.onSubscribe(granted);
    }

    @Override
    public void onNext(List<ByteBuffer> buffers) {
        if (abandoned) {
            return;
        }
        received += buffers.stream().mapToLong(ByteBuffer::remaining).sum();
        if (received > limit) {
            abandoned = true;
            subscription.cancel();
            bytes.onError(new IOException(TOO_LARGE));
            return;
        }
        bytes.onNext(buffers);
    }

    @Override
    public void onError(Throwable failure) {
        if (!abandoned) {
            bytes.onError(failure);
        }
    }

    @Override
    public void onComplete() {
        if (!abandoned) {
            bytes.onComplete();
        }
    }
}
