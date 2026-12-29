package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.ModelLoad;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Request that holds an active slot, with the time it waited and the time it spends in the engine. Closing it, whatever
 * the outcome, adds its durations to the measures and frees the slot, or leaves it to the load it started.
 */
final class Admission implements AutoCloseable {

    private final AdmissionGate.Permit permit;
    private final RequestMetrics metrics;
    private final String client;
    private final String operation;
    private final Duration queued;
    private final Deadline deadline;
    private final ModelLoads loads;
    private final long startedAtNanos = System.nanoTime();
    /** End of the load this request started: the slot is held until then, even once the request ended. */
    private volatile CompletableFuture<Void> load = CompletableFuture.completedFuture(null);

    Admission(AdmissionGate.Permit permit, RequestMetrics metrics, String client, String operation, long waitingSinceNanos,
            Deadline deadline, ModelLoads loads) {
        this.permit = permit;
        this.metrics = metrics;
        this.client = client;
        this.operation = operation;
        this.deadline = deadline;
        this.loads = loads;
        this.queued = Duration.ofNanos(startedAtNanos - waitingSinceNanos);
    }

    /**
     * Time left to the request.
     *
     * @throws GatewayFailure TIMEOUT once its total time is spent
     */
    Duration remaining() {
        return deadline.remaining();
    }

    /** Time spent waiting for the slot. */
    Duration queued() {
        return queued;
    }

    /** Time spent with the slot so far. */
    Duration engine() {
        return Duration.ofNanos(System.nanoTime() - startedAtNanos);
    }

    /**
     * Waits for a model within the time of the request, and loads it when it is not in memory. The load goes on after the
     * request, with its slot, so that a later request finds the model (CHM-01, CHM-02).
     *
     * @throws GatewayFailure TIMEOUT when the load outlasts the request, or the failure of the load
     * @throws InterruptedException when the caller is cancelled; the load goes on
     */
    void await(ModelLoad needed) throws InterruptedException {
        if (needed.done(remaining())) {
            return;
        }
        Duration left = remaining();
        load = loads.start(needed, operation);
        try {
            load.get(TimeUnit.NANOSECONDS.convert(left), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            throw new GatewayFailure(GatewayFailure.Code.TIMEOUT);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof GatewayFailure failure ? failure : new GatewayFailure(GatewayFailure.Code.UNAVAILABLE);
        }
    }

    @Override
    public void close() {
        try {
            metrics.recordAdmitted(client, operation, queued, engine());
        } finally {
            load.whenComplete((loaded, failure) -> permit.close());
        }
    }
}
