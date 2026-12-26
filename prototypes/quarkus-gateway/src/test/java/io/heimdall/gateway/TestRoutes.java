package io.heimdall.gateway;

import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.PromptStrategy;
import java.time.Duration;
import java.util.Optional;

/** Routes with common bounds, for tests that judge neither the total time nor the output length of a usage. */
public final class TestRoutes {

    /** Total time of these routes, above any wait of the tests that use them. */
    static final Duration MAX_TOTAL = Duration.ofSeconds(5);

    private TestRoutes() {
    }

    public static GenerationRoute base(String model, int contextTokens, int outputTokens) {
        return route(model, PromptStrategy.INJECTED, contextTokens, outputTokens);
    }

    static GenerationRoute embedded(String model, int contextTokens, int outputTokens) {
        return route(model, PromptStrategy.EMBEDDED, contextTokens, outputTokens);
    }

    static GenerationRoute route(String model, PromptStrategy strategy, int contextTokens, int outputTokens) {
        return new GenerationRoute(model, strategy, contextTokens, outputTokens, MAX_TOTAL, GenerationRoute.COMMON_OUTPUT_LENGTH,
                Optional.empty());
    }
}
