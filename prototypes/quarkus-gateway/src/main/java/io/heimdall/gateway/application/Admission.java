package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import java.time.Duration;

/**
 * Request that holds an active slot, with the time it waited and the time it spends in the engine. Closing it, whatever
 * the outcome, adds its durations to the measures and frees the slot.
 */
final class Admission implements AutoCloseable {

    private final AdmissionGate.Permit permit;
    private final RequestMetrics metrics;
    private final String client;
    private final String operation;
    private final Duration queued;
    private final long startedAtNanos = System.nanoTime();

    Admission(AdmissionGate.Permit permit, RequestMetrics metrics, String client, String operation, long waitingSinceNanos) {
        this.permit = permit;
        this.metrics = metrics;
        this.client = client;
        this.operation = operation;
        this.queued = Duration.ofNanos(startedAtNanos - waitingSinceNanos);
    }

    /** Time spent waiting for the slot. */
    Duration queued() {
        return queued;
    }

    /** Time spent with the slot so far. */
    Duration engine() {
        return Duration.ofNanos(System.nanoTime() - startedAtNanos);
    }

    @Override
    public void close() {
        try {
            metrics.recordAdmitted(client, operation, queued, engine());
        } finally {
            permit.close();
        }
    }
}
