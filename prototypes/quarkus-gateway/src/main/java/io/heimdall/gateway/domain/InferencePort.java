package io.heimdall.gateway.domain;

import java.time.Duration;

/** Bounded summary operation offered by an inference engine. */
public interface InferencePort {

    /**
     * Produces a complete answer within the remaining time.
     *
     * @param schema schema the answer must follow, or {@code null} for a plain summary
     * @param loading called before the inference, once the request passed every check
     * @throws GatewayFailure CONTEXT_LIMIT, BAD_RESPONSE, UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) throws InterruptedException;

    /** Tells whether an engine that cannot send content away answers in time, whatever its models. Generates nothing. */
    boolean reachable(Duration remaining);

    /**
     * Tells whether the engine holds the approved runtime, in memory or not, as far as it answers in time. Loads and
     * generates nothing, and sends no content: whether the engine may reach a cloud is for {@link #reachable} to tell.
     */
    boolean ready(Duration remaining);

    /** Load of the approved model. It compares and describes its runtime before it loads it. */
    ModelLoad modelLoad();
}
