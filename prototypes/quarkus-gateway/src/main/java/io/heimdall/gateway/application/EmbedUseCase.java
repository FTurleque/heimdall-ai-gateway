package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InputText;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.Recognised;
import io.heimdall.gateway.domain.VectorBatch;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.domain.VectorSignature;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** Authorises, validates, admits and runs one batch of texts, and signs the space of its vectors. */
public final class EmbedUseCase {

    public static final String OPERATION = Operations.VECTORS;
    public static final int MAX_TEXTS = 32;

    /** Bound of the reading of the state of the engine, outside any request. */
    private static final Duration STATE_TIMEOUT = Duration.ofSeconds(2);

    /**
     * Vector model the server approves and the port that reaches it.
     *
     * @param policy model and engine versions the server approves
     * @param port engine that computes the vectors
     */
    public record Engine(VectorPolicy policy, EmbeddingPort port) {
    }

    /** Vectors of the batch in the order of the texts, the signature of their space and the time spent waiting and in the engine. */
    public record Embedding(VectorSignature signature, List<List<Double>> vectors, Duration queued, Duration engine) {

        public Embedding {
            vectors = List.copyOf(vectors);
        }
    }

    private final ClientPolicy clients;
    private final Admitter admitter;
    private final Optional<Engine> engine;

    /** @param engine the approved vector model, or empty when the server policy sets none: every batch is then refused */
    public EmbedUseCase(ClientPolicy clients, Admitter admitter, Optional<Engine> engine) {
        this.clients = clients;
        this.admitter = admitter;
        this.engine = engine;
    }

    public Recognised authorize(String token) {
        return clients.authorize(token, OPERATION);
    }

    /**
     * Runs after {@link #authorize}. The total time starts at {@code receivedAtNanos}. The whole batch succeeds or fails.
     *
     * @param client application found by {@link #authorize}
     * @throws GatewayFailure INVALID_INPUT, UNAVAILABLE, QUOTA_EXHAUSTED, BUSY, TIMEOUT, BAD_RESPONSE, or CONTEXT_LIMIT with the
     *         position of the first text above the context
     */
    public Embedding execute(Client client, List<String> texts, long receivedAtNanos) throws InterruptedException {
        if (!valid(texts)) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        Engine approved = engine.orElseThrow(() -> new GatewayFailure(Code.UNAVAILABLE));
        try (Admission admission = admitter.admit(client, OPERATION, receivedAtNanos)) {
            EngineIdentity before = approved.port().identity(admitter.remaining(receivedAtNanos));
            List<List<Double>> vectors = compute(approved.port(), texts, receivedAtNanos);
            if (!before.equals(approved.port().identity(admitter.remaining(receivedAtNanos)))) {
                // The model or the engine was replaced under the same name while the batch ran.
                throw new GatewayFailure(Code.UNAVAILABLE);
            }
            VectorBatch batch = VectorBatch.checked(vectors, texts.size());
            VectorSignature signature = sign(approved.policy(), before, batch);
            return new Embedding(signature, batch.vectors(), admission.queued(), admission.engine());
        }
    }

    /** Tells whether the policy sets a vector model that the engine holds, with its cloud disabled. Computes no vector. */
    boolean available() {
        if (engine.isEmpty()) {
            return false;
        }
        try {
            engine.get().port().identity(STATE_TIMEOUT);
            return true;
        } catch (GatewayFailure unavailable) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Same bounds as the contract: 1 to {@link #MAX_TEXTS} texts, each within {@link InputText}. */
    private static boolean valid(List<String> texts) {
        return texts != null && !texts.isEmpty() && texts.size() <= MAX_TEXTS && texts.stream().allMatch(InputText::accepts);
    }

    /** One call for the batch. The engine does not say which text is too long: only then are the texts asked one by one. */
    private List<List<Double>> compute(EmbeddingPort port, List<String> texts, long receivedAtNanos) throws InterruptedException {
        try {
            return port.embed(texts, admitter.remaining(receivedAtNanos));
        } catch (GatewayFailure failure) {
            if (failure.code() != Code.CONTEXT_LIMIT) {
                throw failure;
            }
            throw new GatewayFailure(failure.code(), positionOfFirstOverflow(port, texts, receivedAtNanos));
        }
    }

    private int positionOfFirstOverflow(EmbeddingPort port, List<String> texts, long receivedAtNanos) throws InterruptedException {
        for (int index = 0; index < texts.size(); index++) {
            try {
                port.embed(List.of(texts.get(index)), admitter.remaining(receivedAtNanos));
            } catch (GatewayFailure failure) {
                if (failure.code() == Code.CONTEXT_LIMIT) {
                    return index;
                }
                throw failure;
            }
        }
        // The batch overflowed and no text does alone: the engine contradicts itself, and no vector of this search is kept.
        throw new GatewayFailure(Code.BAD_RESPONSE);
    }

    private static VectorSignature sign(VectorPolicy policy, EngineIdentity identity, VectorBatch batch) {
        try {
            return VectorSignature.of(identity.modelDigest(), batch.dimension(), policy.engine(identity));
        } catch (IllegalArgumentException e) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
    }
}
