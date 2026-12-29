package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.OutputCheck;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Reads the usages of the generation and their bounds from the configuration. A refusal names its key. */
final class UsageSettings {

    /** Key of {@link GatewayConfig.Generation#maxTotalCeiling()}. */
    static final String MAX_TOTAL_CEILING = "heimdall.generation.max-total-ceiling";
    /** Key of {@link GatewayConfig.Generation#maxOutputLengthCeiling()}. */
    static final String MAX_OUTPUT_LENGTH_CEILING = "heimdall.generation.max-output-length-ceiling";

    private UsageSettings() {
    }

    /**
     * Reads the usages of each application. Refuses at start-up a route that names neither a model nor a manifest, or
     * both, a manifest whose bounds the configuration repeats or whose status is not admitted (PID-01), a cloud model, a
     * usage outside the form of the contract, and a total time, common or not (CFG-01), or an output length that is not
     * above zero or exceeds the ceiling of the server (BRN-03).
     *
     * @param requireLocal refuses a route whose engine or model would send content away
     */
    static GenerationRoutes routes(GatewayConfig config, Consumer<GenerationRoute> requireLocal) {
        requireCeilings(config);
        Map<String, Map<String, GenerationRoute>> routes = new HashMap<>();
        config.clients().forEach((alias, application) -> {
            Map<String, GenerationRoute> own = new HashMap<>();
            application.generation().forEach((usage, settings) -> {
                String prefix = "heimdall.clients." + alias + ".generation." + usage;
                GenerationRoute route;
                try {
                    route = route(settings, config);
                    requireLocal.accept(route);
                } catch (IllegalArgumentException | IllegalStateException refused) {
                    throw new IllegalStateException(prefix + ": " + refused.getMessage(), refused);
                }
                own.put(usage, bounded(route, settings, prefix, config.generation()));
            });
            routes.put(alias, own);
        });
        try {
            return new GenerationRoutes(routes);
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException("heimdall.clients.<alias>.generation.<usage>: " + refused.getMessage(), refused);
        }
    }

    /**
     * The ceilings cover the common bounds, which a usage without its own keeps. The common total time is checked here and
     * not by {@link Lifecycle}: every route carries it, and would refuse it first without naming its key.
     */
    private static void requireCeilings(GatewayConfig config) {
        Lifecycle.requirePositive("heimdall.admission.max-total", config.admission().maxTotal());
        GatewayConfig.Generation ceilings = config.generation();
        if (ceilings.maxTotalCeiling().compareTo(config.admission().maxTotal()) < 0) {
            throw new IllegalStateException(MAX_TOTAL_CEILING + " (" + ceilings.maxTotalCeiling() + ") must be at least heimdall.admission.max-total ("
                    + config.admission().maxTotal() + ")");
        }
        if (ceilings.maxOutputLengthCeiling() < OutputCheck.COMMON_OUTPUT_LENGTH) {
            throw new IllegalStateException(MAX_OUTPUT_LENGTH_CEILING + " (" + ceilings.maxOutputLengthCeiling() + ") must be at least "
                    + OutputCheck.COMMON_OUTPUT_LENGTH);
        }
    }

    /** Applies the bounds the usage declares. A refusal names the key of the usage and the one of the ceiling. */
    private static GenerationRoute bounded(GenerationRoute common, GatewayConfig.Usage usage, String prefix, GatewayConfig.Generation ceilings) {
        GenerationRoute timed = usage.maxTotal().map(declared -> named(prefix + ".max-total", MAX_TOTAL_CEILING,
                () -> common.withMaxTotal(declared, ceilings.maxTotalCeiling()))).orElse(common);
        if (usage.maxOutputLength().isEmpty()) {
            return timed;
        }
        return named(prefix + ".max-output-length", MAX_OUTPUT_LENGTH_CEILING,
                () -> timed.withMaxOutputLength(usage.maxOutputLength().getAsInt(), ceilings.maxOutputLengthCeiling()));
    }

    private static GenerationRoute named(String key, String ceilingKey, Supplier<GenerationRoute> bound) {
        try {
            return bound.get();
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(key + ": " + refused.getMessage() + ", the value of " + ceilingKey, refused);
        }
    }

    /**
     * A manifest brings its own token bounds; a base model takes those of the engine unless the usage sets its own. The
     * total time and the output length are the common ones.
     */
    private static GenerationRoute route(GatewayConfig.Usage usage, GatewayConfig config) {
        GatewayConfig.Engine engine = config.engine();
        Duration maxTotal = config.admission().maxTotal();
        boolean ownBounds = usage.contextTokens().isPresent() || usage.outputTokens().isPresent();
        if (usage.model().isPresent() == usage.profileManifest().isPresent()) {
            throw new IllegalStateException("exactly one of .model and .profile-manifest is required");
        }
        if (usage.profileManifest().isPresent() && ownBounds) {
            throw new IllegalStateException(".context-tokens and .output-tokens come from the manifest and cannot be set with it");
        }
        return usage.profileManifest().map(manifest -> GenerationRoute.of(ProfileSettings.served(manifest, config),
                        maxTotal, OutputCheck.COMMON_OUTPUT_LENGTH))
                .orElseGet(() -> GenerationRoute.base(usage.model().orElseThrow(),
                        usage.contextTokens().orElse(engine.contextTokens()), usage.outputTokens().orElse(engine.outputTokens()),
                        maxTotal, OutputCheck.COMMON_OUTPUT_LENGTH));
    }
}
