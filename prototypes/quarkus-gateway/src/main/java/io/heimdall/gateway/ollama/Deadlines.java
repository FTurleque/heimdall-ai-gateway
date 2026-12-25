package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.time.Duration;

/** Time left to a caller that makes several calls to the engine. */
final class Deadlines {

    private Deadlines() {
    }

    /** End of a caller that has this much time, as {@link System#nanoTime()}. */
    static long in(Duration remaining) {
        return System.nanoTime() + remaining.toNanos();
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
