package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.ModelLoad;
import java.time.Duration;
import java.util.Map;

/**
 * Loads a model by a call without any input: the engine answers once the model is in memory. The caller has checked before
 * that the engine keeps content here and holds the expected runtime.
 *
 * @param contextTokens context the body sends, or 0 when the runtime keeps its own
 * @param path operation of the engine that the model serves
 * @param body call without input, with the context of the inferences that follow
 */
record EngineLoad(EngineHttp http, EngineModels models, String model, int contextTokens, String path, Map<String, Object> body)
        implements ModelLoad {

    private static final int MAX_BYTES = 1 << 20;

    EngineLoad {
        body = Map.copyOf(body);
    }

    @Override
    public boolean done(Duration remaining) throws InterruptedException {
        return models.loaded(model, contextTokens, remaining);
    }

    @Override
    public void run(Duration limit) throws InterruptedException {
        http.post(path, body, limit, MAX_BYTES);
    }
}
