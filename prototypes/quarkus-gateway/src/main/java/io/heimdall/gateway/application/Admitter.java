package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.SummaryFailure;
import java.time.Duration;

/** Gives a request its place in the admission queue and the time it has left, for every operation alike. */
final class Admitter {

    private final AdmissionGate gate;
    private final Duration maxWait;
    private final Duration maxTotal;

    Admitter(AdmissionGate gate, Duration maxWait, Duration maxTotal) {
        this.gate = gate;
        this.maxWait = maxWait;
        this.maxTotal = maxTotal;
    }

    /** An exhausted queue wait is BUSY; a wait cut short by the total time is TIMEOUT. */
    AdmissionGate.Permit admit(long receivedAtNanos) throws InterruptedException {
        Duration remaining = remaining(receivedAtNanos);
        boolean deadlineFirst = remaining.compareTo(maxWait) < 0;
        try {
            return gate.acquire(deadlineFirst ? remaining : maxWait);
        } catch (SummaryFailure refused) {
            if (deadlineFirst) {
                remaining(receivedAtNanos);
            }
            throw refused;
        }
    }

    /** Time left of the total, counted from the reception of the request. */
    Duration remaining(long receivedAtNanos) {
        Duration left = maxTotal.minusNanos(System.nanoTime() - receivedAtNanos);
        if (left.isNegative() || left.isZero()) {
            throw new SummaryFailure(SummaryFailure.Code.TIMEOUT);
        }
        return left;
    }
}
