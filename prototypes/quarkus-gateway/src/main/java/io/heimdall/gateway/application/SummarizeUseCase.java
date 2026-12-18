package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.SummaryFailure;
import java.time.Duration;

/** Authorises, validates, admits and runs one summary. */
public final class SummarizeUseCase {

    public static final String OPERATION = Operations.SUMMARY;
    public static final int MAX_TEXT_LENGTH = 12_000;

    /** Completed answer and the time spent waiting and in the engine. */
    public record Summary(Answer answer, Duration queued, Duration engine) {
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

    /**
     * Runs after {@link #authorize}. The total time starts at {@code receivedAtNanos}.
     *
     * @param schema schema the answer must follow, or {@code null} for a plain summary
     */
    public Summary execute(String text, OutputSchema schema, long receivedAtNanos) throws InterruptedException {
        if (text == null || text.isBlank() || text.length() > MAX_TEXT_LENGTH) {
            throw new SummaryFailure(SummaryFailure.Code.INVALID_INPUT);
        }
        long waitingSince = System.nanoTime();
        try (AdmissionGate.Permit permit = admit(receivedAtNanos)) {
            long startedAt = System.nanoTime();
            Answer answer = inference.summarize(text, schema, remaining(receivedAtNanos));
            return new Summary(answer, Duration.ofNanos(startedAt - waitingSince), Duration.ofNanos(System.nanoTime() - startedAt));
        }
    }

    /** An exhausted queue wait is BUSY; a wait cut short by the total time is TIMEOUT. */
    private AdmissionGate.Permit admit(long receivedAtNanos) throws InterruptedException {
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

    private Duration remaining(long receivedAtNanos) {
        Duration left = maxTotal.minusNanos(System.nanoTime() - receivedAtNanos);
        if (left.isNegative() || left.isZero()) {
            throw new SummaryFailure(SummaryFailure.Code.TIMEOUT);
        }
        return left;
    }
}
