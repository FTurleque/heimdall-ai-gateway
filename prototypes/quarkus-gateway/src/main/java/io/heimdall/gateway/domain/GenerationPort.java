package io.heimdall.gateway.domain;

import java.time.Duration;

/** Bounded generation offered by an inference engine, for the route of one usage. */
public interface GenerationPort {

    /**
     * Produces a complete answer within the remaining time, in one call and without any retry.
     *
     * @param route model and bounds the server chose for the usage
     * @param request request the route accepted
     * @throws GatewayFailure CONTEXT_LIMIT, BAD_RESPONSE, UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    Answer generate(GenerationRoute route, GenerationRequest request, Duration remaining) throws InterruptedException;

    /**
     * Pushes a text output to the sink as the engine produces it, within the remaining time, in one call and without any
     * retry. A failure may follow pieces already pushed.
     *
     * @param route model and bounds the server chose for the usage
     * @param request request the route accepted, without schema
     * @param sink receiver of the pieces, called on the thread of the caller
     * @return how the engine ended the output
     * @throws GatewayFailure CONTEXT_LIMIT, BAD_RESPONSE, UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    StreamEnd stream(GenerationRoute route, GenerationRequest request, Duration remaining, FragmentSink sink) throws InterruptedException;
}
