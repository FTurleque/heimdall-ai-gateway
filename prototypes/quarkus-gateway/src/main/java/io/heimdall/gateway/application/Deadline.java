package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.GatewayFailure;
import java.time.Duration;

/**
 * End of the total time of one request.
 *
 * @param receivedAtNanos reception of the request, from which the total time runs
 * @param maxTotal total time of the request
 */
record Deadline(long receivedAtNanos, Duration maxTotal) {

    /** @throws GatewayFailure TIMEOUT once the total time is spent */
    Duration remaining() {
        Duration left = maxTotal.minusNanos(System.nanoTime() - receivedAtNanos);
        if (!left.isPositive()) {
            throw new GatewayFailure(GatewayFailure.Code.TIMEOUT);
        }
        return left;
    }
}
