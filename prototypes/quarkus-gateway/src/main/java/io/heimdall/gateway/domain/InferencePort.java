package io.heimdall.gateway.domain;

import java.time.Duration;

/** Bounded summary operation offered by an inference engine. */
public interface InferencePort {

    /**
     * Produces a complete answer within the remaining time.
     *
     * @param schema schema the answer must follow, or {@code null} for a plain summary
     * @throws GatewayFailure CONTEXT_LIMIT, BAD_RESPONSE, UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    Answer summarize(String text, OutputSchema schema, Duration remaining) throws InterruptedException;

    /** Tells whether an engine that cannot send content away answers in time, whatever its models. Generates nothing. */
    boolean reachable(Duration remaining);

    /**
     * Tells whether the approved model is loaded, as far as the engine answers in time. Generates nothing and sends no
     * content: whether the engine may reach a cloud is for {@link #reachable} to tell.
     */
    boolean ready(Duration remaining);

    /**
     * Loads the approved model, or extends the time it stays loaded. May take minutes on a cold disk.
     *
     * @throws GatewayFailure UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller stops
     */
    void load() throws InterruptedException;
}
