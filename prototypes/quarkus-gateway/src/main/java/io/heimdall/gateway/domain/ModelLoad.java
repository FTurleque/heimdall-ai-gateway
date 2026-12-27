package io.heimdall.gateway.domain;

import java.time.Duration;

/** Load of one model by the engine. It sends no content and computes nothing. */
public interface ModelLoad {

    /**
     * Tells whether the engine has the model in memory.
     *
     * @throws GatewayFailure UNAVAILABLE for an engine out of reach, BAD_RESPONSE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    boolean done(Duration remaining) throws InterruptedException;

    /**
     * Loads the model, or extends the time it stays in memory. May take minutes on a cold disk. The engine
     * abandons the load when this call ends early: the time of the request that needs it is no bound for it.
     *
     * @param limit longest time of the call
     * @throws GatewayFailure UNAVAILABLE, BAD_RESPONSE or TIMEOUT
     * @throws InterruptedException when the caller stops
     */
    void run(Duration limit) throws InterruptedException;
}
