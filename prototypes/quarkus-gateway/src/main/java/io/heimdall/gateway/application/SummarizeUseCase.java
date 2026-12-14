package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.SummaryFailure;
import java.time.Duration;

/** Authorises, validates, admits and runs one summary. */
public final class SummarizeUseCase {

    public static final String OPERATION = "summary";
    public static final int MAX_TEXT_LENGTH = 12_000;

    /** Completed summary and the time spent waiting and in the engine. */
    public record Summary(String text, Duration queued, Duration engine) {
    }

    private final ClientPolicy policy;
    private final AdmissionGate gate;
    private final InferencePort inference;
    private final Duration maxWait;
    private final Duration maxTotal;

    public SummarizeUseCase(ClientPolicy policy, AdmissionGate gate, InferencePort inference, Duration maxWait, Duration maxTotal) {
        this.policy = policy;
        this.gate = gate;
        this.inference = inference;
        this.maxWait = maxWait;
        this.maxTotal = maxTotal;
    }

    public Client authorize(String token) {
        return policy.authorize(token, OPERATION);
    }

    /** Runs after {@link #authorize}. The total time starts at {@code receivedAtNanos}. */
    public Summary execute(String text, long receivedAtNanos) throws InterruptedException {
        if (text == null || text.isBlank() || text.length() > MAX_TEXT_LENGTH) {
            throw new SummaryFailure(SummaryFailure.Code.INVALID_INPUT);
        }
        long waitingSince = System.nanoTime();
        Duration remaining = remaining(receivedAtNanos);
        try (AdmissionGate.Permit permit = gate.acquire(remaining.compareTo(maxWait) < 0 ? remaining : maxWait)) {
            long startedAt = System.nanoTime();
            String summary = inference.summarize(text, remaining(receivedAtNanos));
            return new Summary(summary, Duration.ofNanos(startedAt - waitingSince), Duration.ofNanos(System.nanoTime() - startedAt));
        }
    }

    private Duration remaining(long receivedAtNanos) {
        Duration left = maxTotal.minusNanos(System.nanoTime() - receivedAtNanos);
        if (left.isNegative() || left.isZero()) {
            throw new SummaryFailure(SummaryFailure.Code.TIMEOUT);
        }
        return left;
    }
}
