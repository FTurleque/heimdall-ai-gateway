package io.heimdall.client;

import java.time.Instant;
import java.util.List;

/**
 * Usage counters of every application since the gateway started, for a token that holds the {@code metrics} right.
 *
 * @param since start of the gateway: two readings compare only when it is the same
 * @param requests requests over, by application, operation and outcome
 * @param admitted requests that got a place, with the sum of their durations
 */
public record Metrics(Instant since, List<RequestCount> requests, List<AdmittedLoad> admitted) {

    public Metrics {
        requests = List.copyOf(requests);
        admitted = List.copyOf(admitted);
    }

    /** @param outcome {@code OK}, an error code, or {@code CANCELLED} */
    public record RequestCount(String client, String operation, String outcome, long count) {
    }

    /** Durations are sums, in milliseconds. */
    public record AdmittedLoad(String client, String operation, long count, long queuedMs, long engineMs) {
    }
}
