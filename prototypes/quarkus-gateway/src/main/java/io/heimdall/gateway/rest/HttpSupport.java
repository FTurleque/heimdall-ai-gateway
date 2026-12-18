package io.heimdall.gateway.rest;

import java.time.Duration;
import java.util.Locale;

/** Reading of the shared parts of a request and of its timing header. */
final class HttpSupport {

    /** Status of a request the client abandoned. */
    static final int CLIENT_CLOSED_REQUEST = 499;

    private static final String BEARER = "Bearer ";

    private HttpSupport() {
    }

    /** Token of an {@code Authorization} header, or {@code null} when it holds none. */
    static String bearer(String authorization) {
        return authorization != null && authorization.startsWith(BEARER) ? authorization.substring(BEARER.length()) : null;
    }

    /** Value of the {@code Server-Timing} header for the two phases of a request. */
    static String serverTiming(Duration queued, Duration engine) {
        return "queue;dur=" + millis(queued) + ", engine;dur=" + millis(engine);
    }

    private static String millis(Duration duration) {
        return String.format(Locale.ROOT, "%.3f", duration.toNanos() / 1_000_000.0);
    }
}
