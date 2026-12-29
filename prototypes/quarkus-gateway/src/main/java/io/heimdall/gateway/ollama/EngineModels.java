package io.heimdall.gateway.ollama;

import com.fasterxml.jackson.databind.JsonNode;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.time.Duration;
import java.util.Optional;

/** What the engine states about itself and the models it holds, without any inference. */
final class EngineModels {

    private static final int MAX_BYTES = 1 << 20;
    /** Tag the engine gives a model named without one. */
    private static final String DEFAULT_TAG = ":latest";

    private final EngineHttp http;

    EngineModels(EngineHttp http) {
        this.http = http;
    }

    /**
     * A local model name can point to a remote one: only an engine with its cloud disabled keeps content here.
     *
     * @throws GatewayFailure UNAVAILABLE for an engine that does not state it, or states it in an unreadable way (LOC-03)
     */
    void requireCloudDisabled(Duration remaining) throws InterruptedException {
        if (!cloudDisabled(remaining)) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
    }

    private boolean cloudDisabled(Duration remaining) throws InterruptedException {
        try {
            return http.tree(http.get("/api/status", remaining, MAX_BYTES)).path("cloud").path("disabled").asBoolean(false);
        } catch (GatewayFailure failure) {
            if (failure.code() == Code.BAD_RESPONSE) {
                // No inference took place: the answer at fault is the state of the engine, not an output.
                return false;
            }
            throw failure;
        }
    }

    /** Digest of the manifest of a model as the engine lists it, empty when the engine does not hold the model. */
    Optional<String> digest(String model, Duration remaining) throws InterruptedException {
        for (JsonNode entry : http.tree(http.get("/api/tags", remaining, MAX_BYTES)).path("models")) {
            if (names(model, entry.path("name").asText()) || names(model, entry.path("model").asText())) {
                return Optional.of(entry.path("digest").asText(""));
            }
        }
        return Optional.empty();
    }

    /**
     * Tells whether the engine has a model in memory with the context a call needs: it loads the model again for another one.
     *
     * @param contextTokens context the call sends, or 0 when it sends none
     */
    boolean loaded(String model, int contextTokens, Duration remaining) throws InterruptedException {
        for (JsonNode entry : http.tree(http.get("/api/ps", remaining, MAX_BYTES)).path("models")) {
            if (names(model, entry.path("name").asText()) && holds(entry.path("context_length"), contextTokens)) {
                return true;
            }
        }
        return false;
    }

    /** An engine that states no context leaves the name alone to tell. */
    private static boolean holds(JsonNode context, int contextTokens) {
        return contextTokens == 0 || !context.isNumber() || context.asInt() == contextTokens;
    }

    /** Version of the engine as it gives it, empty text when it gives none. */
    String version(Duration remaining) throws InterruptedException {
        return http.tree(http.get("/api/version", remaining, MAX_BYTES)).path("version").asText("");
    }

    /** Tells whether the engine lists the model under this name: a model named without a tag gets the default one. */
    static boolean names(String model, String listed) {
        return model.equals(listed) || model.indexOf(':', model.lastIndexOf('/') + 1) < 0 && listed.equals(model + DEFAULT_TAG);
    }
}
