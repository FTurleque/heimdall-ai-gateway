package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** Time left to a caller that makes several calls to the engine. */
final class Deadlines {

    private Deadlines() {
    }

    /**
     * End of a caller that has this much time, as {@link System#nanoTime()}. Only {@link #until} reads it: the end may be past
     * the largest value of the clock, and a difference alone survives this overflow. A duration below zero ends now, because
     * the difference with the smallest value would overflow in its turn.
     */
    static long in(Duration remaining) {
        return System.nanoTime() + Math.max(0, TimeUnit.NANOSECONDS.convert(remaining));
    }

    /** @throws GatewayFailure TIMEOUT once the deadline has passed */
    static Duration until(long deadline) {
        long left = deadline - System.nanoTime();
        if (left <= 0) {
            throw new GatewayFailure(Code.TIMEOUT);
        }
        return Duration.ofNanos(left);
    }
}
