package io.heimdall.gateway.domain;

import java.time.Duration;
import java.util.List;

/** Vector operation offered by an inference engine. */
public interface EmbeddingPort {

    /**
     * Reads, from an engine that cannot send content away, the manifest digest of the approved model and the version of
     * the engine. Generates nothing.
     *
     * @throws GatewayFailure UNAVAILABLE when the model is absent or the engine may reach a cloud, BAD_RESPONSE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    EngineIdentity identity(Duration remaining) throws InterruptedException;

    /**
     * Computes one vector per text in one call, without truncating any text. The vectors are not checked.
     *
     * @throws GatewayFailure CONTEXT_LIMIT without position when a text exceeds the context, BAD_RESPONSE, UNAVAILABLE or TIMEOUT
     * @throws InterruptedException when the caller is cancelled
     */
    List<List<Double>> embed(List<String> texts, Duration remaining) throws InterruptedException;
}
