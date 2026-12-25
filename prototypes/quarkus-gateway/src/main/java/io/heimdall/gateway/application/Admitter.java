package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.GatewayFailure;
import java.time.Duration;

/**
 * Gives a request its place in the queue of its application and the time it has left. One instance serves every
 * operation, so that they share the queue and the quota of the application.
 */
public final class Admitter {

    private final AdmissionGate gate;
    private final ClientQuota quota;
    private final RequestMetrics metrics;
    private final Duration maxWait;
    private final Duration maxTotal;

    public Admitter(AdmissionGate gate, ClientQuota quota, RequestMetrics metrics, Duration maxWait, Duration maxTotal) {
        this.gate = gate;
        this.quota = quota;
        this.metrics = metrics;
        this.maxWait = maxWait;
        this.maxTotal = maxTotal;
    }

    /**
     * Checks the quota, then waits for a slot. A request refused by a full queue is not counted; one admitted to the
     * queue stays counted, whatever its outcome.
     *
     * @param operation operation whose measures receive the durations of the request
     * @throws GatewayFailure QUOTA_EXHAUSTED; BUSY for a full queue or an exhausted wait; TIMEOUT for a wait cut short
     *         by the total time
     */
    Admission admit(Client client, String operation, long receivedAtNanos) throws InterruptedException {
        long waitingSince = System.nanoTime();
        Duration remaining = remaining(receivedAtNanos);
        boolean deadlineFirst = remaining.compareTo(maxWait) < 0;
        AdmissionGate.Place place = enter(client);
        try {
            AdmissionGate.Permit permit = place.await(deadlineFirst ? remaining : maxWait);
            return new Admission(permit, metrics, client.alias(), operation, waitingSince);
        } catch (GatewayFailure refused) {
            if (deadlineFirst) {
                remaining(receivedAtNanos);
            }
            throw refused;
        }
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

    /** Time left of the total, counted from the reception of the request. */
    Duration remaining(long receivedAtNanos) {
        Duration left = maxTotal.minusNanos(System.nanoTime() - receivedAtNanos);
        if (left.isNegative() || left.isZero()) {
            throw new GatewayFailure(GatewayFailure.Code.TIMEOUT);
        }
        return left;
    }
}
