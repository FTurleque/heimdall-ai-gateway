package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.InputText;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.Recognised;
import java.time.Duration;

/** Authorises, validates, admits and runs one summary. */
public final class SummarizeUseCase {

    public static final String OPERATION = Operations.SUMMARY;

    /** Completed answer and the time spent waiting and in the engine. */
    public record Summary(Answer answer, Duration queued, Duration engine) {
    }

    private final ClientPolicy policy;
    private final Admitter admitter;
    private final InferencePort inference;

    public SummarizeUseCase(ClientPolicy policy, Admitter admitter, InferencePort inference) {
        this.policy = policy;
        this.admitter = admitter;
        this.inference = inference;
    }

    public Recognised authorize(String token) {
        return policy.authorize(token, OPERATION);
    }

    /**
     * Runs after {@link #authorize}. The total time starts at {@code receivedAtNanos}.
     *
     * @param client application found by {@link #authorize}
     * @param schema schema the answer must follow, or {@code null} for a plain summary
     */
    public Summary execute(Client client, String text, OutputSchema schema, long receivedAtNanos) throws InterruptedException {
        if (!InputText.accepts(text)) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        try (Admission admission = admitter.admit(client, OPERATION, receivedAtNanos)) {
            Answer answer = inference.summarize(text, schema, admission.remaining(), admission::await);
            return new Summary(answer, admission.queued(), admission.engine());
        }
    }
}
