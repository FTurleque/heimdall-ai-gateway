package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.GatewayFailure;
import java.time.Duration;

/**
 * Gives a request its place in the queue of its application, within its total time. One instance serves every
 * operation, so that they share the queue and the quota of the application.
 */
public final class Admitter implements AutoCloseable {

    private final AdmissionGate gate;
    private final ClientQuota quota;
    private final RequestMetrics metrics;
    private final Duration maxWait;
    private final Duration commonMaxTotal;
    private final ModelLoads loads;

    /**
     * @param maxWait longest wait for a slot, whatever the operation and the usage
     * @param commonMaxTotal total time of a request that has none of its own
     * @param loadTimeout longest load of a model, which may outlast its request
     */
    public Admitter(AdmissionGate gate, ClientQuota quota, RequestMetrics metrics, Duration maxWait, Duration commonMaxTotal,
            Duration loadTimeout) {
        this.gate = gate;
        this.quota = quota;
        this.metrics = metrics;
        this.maxWait = maxWait;
        this.commonMaxTotal = commonMaxTotal;
        this.loads = new ModelLoads(loadTimeout);
    }

    /** Admits a request within the common total time. See {@link #admit(Client, String, long, Duration)}. */
    Admission admit(Client client, String operation, long receivedAtNanos) throws InterruptedException {
        return admit(client, operation, receivedAtNanos, commonMaxTotal);
    }

    /**
     * Checks the quota, then waits for a slot. A request refused by a full queue is not counted; one admitted to the
     * queue stays counted, whatever its outcome.
     *
     * @param operation operation whose measures receive the durations of the request
     * @param maxTotal total time of the request, counted from its reception; the wait for a slot is part of it
     * @throws GatewayFailure QUOTA_EXHAUSTED; BUSY for a full queue or an exhausted wait; TIMEOUT for a wait cut short
     *         by the total time
     */
    Admission admit(Client client, String operation, long receivedAtNanos, Duration maxTotal) throws InterruptedException {
        Deadline deadline = new Deadline(receivedAtNanos, maxTotal);
        long waitingSince = System.nanoTime();
        Duration remaining = deadline.remaining();
        boolean deadlineFirst = remaining.compareTo(maxWait) < 0;
        AdmissionGate.Place place = enter(client);
        try {
            AdmissionGate.Permit permit = place.await(deadlineFirst ? remaining : maxWait);
            return new Admission(permit, metrics, client.alias(), operation, waitingSince, deadline, loads);
        } catch (GatewayFailure refused) {
            if (deadlineFirst) {
                deadline.remaining();
            }
            throw refused;
        }
    }

    /** Stops the loads that outlast their request. */
    @Override
    public void close() {
        loads.close();
    }

    private AdmissionGate.Place enter(Client client) {
        ClientQuota.Reservation reservation = quota.reserve(client);
        try {
            return gate.enter(client);
        } catch (GatewayFailure full) {
            reservation.giveBack();
            throw full;
        }
    }
}
