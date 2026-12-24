package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;

/** Authorises, validates, admits and runs one summary. */
public final class SummarizeUseCase {

    public static final String OPERATION = Operations.SUMMARY;
    /** Bound of the text, in code points. */
    public static final int MAX_TEXT_LENGTH = 12_000;

    /** Completed answer and the time spent waiting and in the engine. */
    public record Summary(Answer answer, Duration queued, Duration engine) {
    }

    private final ClientPolicy policy;
    private final Admitter admitter;
    private final InferencePort inference;

    public SummarizeUseCase(ClientPolicy policy, AdmissionGate gate, InferencePort inference, Duration maxWait, Duration maxTotal) {
        this.policy = policy;
        this.admitter = new Admitter(gate, maxWait, maxTotal);
        this.inference = inference;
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
        if (text == null || text.isBlank() || text.codePointCount(0, text.length()) > MAX_TEXT_LENGTH) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        long waitingSince = System.nanoTime();
        try (AdmissionGate.Permit permit = admitter.admit(receivedAtNanos)) {
            long startedAt = System.nanoTime();
            Answer answer = inference.summarize(text, schema, admitter.remaining(receivedAtNanos));
            return new Summary(answer, Duration.ofNanos(startedAt - waitingSince), Duration.ofNanos(System.nanoTime() - startedAt));
        }
    }
}
