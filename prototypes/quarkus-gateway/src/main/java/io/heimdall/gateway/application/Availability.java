package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * State of each operation, read from the policy and the engine without any inference nor computation of vectors. One
 * reading runs at a time: the probes that come meanwhile share it, and none is kept once it ended.
 */
public final class Availability {

    /**
     * Operations the service can run now.
     *
     * @param summary the approved model is loaded and warmed up
     * @param vectors the policy sets a vector model and the engine holds it, as its profile declares it when the policy names
     *         a manifest; its first request may still have to load it
     * @param generation the policy declares a usage and the engine answers; the model of a usage is not looked up, so that
     *         nothing of the usages shows
     */
    public record States(boolean summary, boolean vectors, boolean generation) {
    }

    /** Bound of a whole reading, below the 5 s a probe usually waits. */
    public static final Duration READING_TIMEOUT = Duration.ofSeconds(3);

    private final InferencePort inference;
    private final ModelKeeper keeper;
    private final EmbedUseCase vectors;
    private final GenerationRoutes routes;
    /** Reading in progress, or null. */
    private final AtomicReference<CompletableFuture<States>> reading = new AtomicReference<>();

    public Availability(InferencePort inference, ModelKeeper keeper, EmbedUseCase vectors, GenerationRoutes routes) {
        this.inference = inference;
        this.keeper = keeper;
        this.vectors = vectors;
        this.routes = routes;
    }

    /** Joins the reading in progress, or starts one in a thread of its own: the departure of a probe stops no other. */
    public States states() {
        CompletableFuture<States> own = new CompletableFuture<>();
        CompletableFuture<States> running = reading.compareAndExchange(null, own);
        if (running != null) {
            return running.join();
        }
        return own.completeAsync(this::readOnce, Thread::startVirtualThread).join();
    }

    private States readOnce() {
        try {
            return read(System.nanoTime() + READING_TIMEOUT.toNanos());
        } finally {
            // Before its end shows: a probe that saw it starts a new reading.
            reading.set(null);
        }
    }

    /** Asks an engine out of reach once only. An operation the engine has no time left to tell is unavailable. */
    private States read(long deadline) {
        if (!inference.reachable(until(deadline))) {
            return new States(false, false, false);
        }
        return new States(keeper.ready(until(deadline)), vectors.available(until(deadline)), routes.declaresAny());
    }

    private static Duration until(long deadline) {
        return Duration.ofNanos(deadline - System.nanoTime());
    }
}
