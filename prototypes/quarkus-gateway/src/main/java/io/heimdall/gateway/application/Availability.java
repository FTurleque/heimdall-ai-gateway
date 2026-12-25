package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;

/** State of each operation, read from the policy and the engine without any inference nor computation of vectors. */
public final class Availability {

    /**
     * Operations the service can run now.
     *
     * @param summary the approved model is loaded and warmed up
     * @param vectors the policy sets a vector model and the engine holds it; its first request may still have to load it
     * @param generation the policy declares a usage and the engine answers; the model of a usage is not looked up, so that
     *         nothing of the usages shows
     */
    public record States(boolean summary, boolean vectors, boolean generation) {
    }

    private final InferencePort inference;
    private final ModelKeeper keeper;
    private final EmbedUseCase vectors;
    private final GenerationRoutes routes;

    public Availability(InferencePort inference, ModelKeeper keeper, EmbedUseCase vectors, GenerationRoutes routes) {
        this.inference = inference;
        this.keeper = keeper;
        this.vectors = vectors;
        this.routes = routes;
    }

    /** Asks an engine out of reach once only: each further question would wait for its own connection. */
    public States states() {
        if (!inference.reachable()) {
            return new States(false, false, false);
        }
        return new States(keeper.ready(), vectors.available(), routes.declaresAny());
    }
}
