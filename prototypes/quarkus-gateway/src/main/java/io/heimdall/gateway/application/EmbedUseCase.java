package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.VectorBatch;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.domain.VectorSignature;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Authorises, validates, admits and runs one batch of texts, and signs the space of its vectors. */
public final class EmbedUseCase {

    public static final String OPERATION = Operations.VECTORS;
    public static final int MAX_TEXTS = 32;
    /** Bound of a text, in code points. */
    public static final int MAX_TEXT_LENGTH = 12_000;

    /** The {@code \S} of the contract pattern: any character but the white space and line terminators of ECMAScript. */
    private static final Pattern NOT_BLANK =
            Pattern.compile("[^\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]");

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
    public EmbedUseCase(ClientPolicy clients, AdmissionGate gate, Optional<Engine> engine, Duration maxWait, Duration maxTotal) {
        this.clients = clients;
        this.admitter = new Admitter(gate, maxWait, maxTotal);
        this.engine = engine;
    }

    public Client authorize(String token) {
        return clients.authorize(token, OPERATION);
    }

    /**
     * Runs after {@link #authorize}. The total time starts at {@code receivedAtNanos}. The whole batch succeeds or fails.
     *
     * @throws GatewayFailure INVALID_INPUT, UNAVAILABLE, BUSY, TIMEOUT, BAD_RESPONSE, or CONTEXT_LIMIT with the position
     *         of the first text above the context
     */
    public Embedding execute(List<String> texts, long receivedAtNanos) throws InterruptedException {
        if (!valid(texts)) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        Engine approved = engine.orElseThrow(() -> new GatewayFailure(Code.UNAVAILABLE));
        long waitingSince = System.nanoTime();
        try (AdmissionGate.Permit permit = admitter.admit(receivedAtNanos)) {
            long startedAt = System.nanoTime();
            EngineIdentity before = approved.port().identity(admitter.remaining(receivedAtNanos));
            List<List<Double>> vectors = compute(approved.port(), texts, receivedAtNanos);
            if (!before.equals(approved.port().identity(admitter.remaining(receivedAtNanos)))) {
                // The model or the engine was replaced under the same name while the batch ran.
                throw new GatewayFailure(Code.UNAVAILABLE);
            }
            VectorBatch batch = VectorBatch.checked(vectors, texts.size());
            VectorSignature signature = sign(approved.policy(), before, batch);
            return new Embedding(signature, batch.vectors(), Duration.ofNanos(startedAt - waitingSince),
                    Duration.ofNanos(System.nanoTime() - startedAt));
        }
    }

    /** Same bounds as the contract: at most {@link #MAX_TEXT_LENGTH} code points, and at least one character that is not a blank. */
    private static boolean valid(List<String> texts) {
        return texts != null && !texts.isEmpty() && texts.size() <= MAX_TEXTS && texts.stream()
                .noneMatch(text -> text == null || text.codePointCount(0, text.length()) > MAX_TEXT_LENGTH
                        || !NOT_BLANK.matcher(text).find());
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
