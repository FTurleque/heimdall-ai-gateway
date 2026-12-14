package io.heimdall.gateway.domain;

import java.time.Duration;

/** Bounded summary operation offered by an inference engine. */
public interface InferencePort {

    /**
     * Produces a complete summary within the remaining time.
     *
     * @throws SummaryFailure CONTEXT_LIMIT, BAD_RESPONSE, UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    String summarize(String text, Duration remaining) throws InterruptedException;

    /** Tells whether the approved model is available, without generating anything. */
    boolean ready();
}
