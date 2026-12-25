package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.Availability;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.TokenRank;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.heimdall.gateway.ollama.OllamaEmbeddings;
import io.heimdall.gateway.watchtower.ManifestReader;
import io.smallrye.config.ConfigValue;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Assembles the plain Java objects from the configuration. */
public class GatewayFactory {

    @Produces
    @Singleton
    AdmissionGate admissionGate(GatewayConfig config) {
        return new AdmissionGate(config.admission().active());
    }

    @Produces
    @Singleton
    RequestMetrics requestMetrics() {
        return new RequestMetrics(Instant.now());
    }

    /** One instance for every operation: they share the queue and the quota of an application. */
    @Produces
    @Singleton
    Admitter admitter(GatewayConfig config, AdmissionGate gate, RequestMetrics metrics) {
        return new Admitter(gate, new ClientQuota(System::nanoTime), metrics, config.admission().maxWait(),
                config.admission().maxTotal());
    }

    /** Refuses at start-up an invalid manifest (PRS-01) and a second owner of the instruction (PRS-04). */
    @Produces
    @Singleton
    ModelProfile modelProfile(GatewayConfig config) {
        GatewayConfig.Engine engine = config.engine();
        ModelProfile profile = engine.profileManifest().map(manifest -> ManifestReader.read(Path.of(manifest)))
                .orElseGet(() -> ModelProfile.base(engine.model(), engine.contextTokens(), engine.outputTokens()));
        profile.requireInstructionOwner(SummarizeUseCase.OPERATION, engine.instruction().isPresent());
        return profile;
    }

    /** One adapter for the summary and the generation: both reach the same engine. */
    @Produces
    @Singleton
    OllamaAdapter ollama(GatewayConfig config, ModelProfile profile, ObjectMapper json) {
        GatewayConfig.Engine engine = config.engine();
        return new OllamaAdapter(new OllamaAdapter.Settings(engine.url(), engine.allowedHosts().orElse(Set.of()), profile,
                engine.instruction(), engine.messageTemplate(), engine.seed(), engine.keepAlive(), engine.loadTimeout()), json);
    }

    @Produces
    @Singleton
    ModelKeeper modelKeeper(GatewayConfig config, AdmissionGate gate, InferencePort inference) {
        return new ModelKeeper(inference, gate, config.engine().refreshPeriod(), config.engine().loadTimeout());
    }

    /** Refuses at start-up the reserved alias, meaningless limits, common ones included, and a token blank, unresolved or declared twice (JET-03). */
    @Produces
    @Singleton
    ClientPolicy clientPolicy(GatewayConfig config) {
        ClientLimits common = limits("heimdall.admission", config.admission().queued(), config.admission().hourlyQuota());
        List<DeclaredToken> tokens = new ArrayList<>();
        config.clients().forEach((alias, application) -> {
            if (RequestMetrics.ANONYMOUS.equals(alias)) {
                throw new IllegalStateException("heimdall.clients." + alias + ": this name stands for the requests of no application");
            }
            ClientLimits own = limits("heimdall.clients." + alias, application.queued().orElse(common.queued()),
                    application.hourlyQuota().orElse(common.hourlyQuota()));
            // The same client for both tokens: one queue and one quota.
            Client client = new Client(alias, application.operations(), own);
            String prefix = "heimdall.clients." + alias;
            tokens.add(new DeclaredToken(prefix + ".token", application.token(), client, TokenRank.CURRENT));
            ConfigValue next = application.nextToken();
            if (next.getValue() != null) {
                tokens.add(new DeclaredToken(prefix + ".next-token", next.getValue(), client, TokenRank.NEXT));
            } else if (next.getRawValue() != null) {
                // Starting without it would refuse the new token once the application switches.
                throw new IllegalStateException(prefix + ".next-token names a property that does not exist");
            }
        });
        try {
            return new ClientPolicy(tokens);
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(refused.getMessage(), refused);
        }
    }

    /** Names the configuration keys at fault. */
    private static ClientLimits limits(String prefix, int queued, int hourlyQuota) {
        try {
            return new ClientLimits(queued, hourlyQuota);
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(prefix + ".queued or " + prefix + ".hourly-quota: " + refused.getMessage(), refused);
        }
    }

    @Produces
    @Singleton
    SummarizeUseCase summarize(ClientPolicy clients, Admitter admitter, InferencePort inference) {
        return new SummarizeUseCase(clients, admitter, inference);
    }

    /**
     * Reads the usages of each application. Refuses at start-up a route that names neither a model nor a manifest, or
     * both, a manifest whose bounds the configuration repeats, a cloud model and a usage outside the form of the contract.
     */
    @Produces
    @Singleton
    GenerationRoutes generationRoutes(GatewayConfig config, OllamaAdapter ollama) {
        Map<String, Map<String, GenerationRoute>> routes = new HashMap<>();
        config.clients().forEach((alias, application) -> {
            Map<String, GenerationRoute> own = new HashMap<>();
            application.generation().forEach((usage, settings) -> {
                String prefix = "heimdall.clients." + alias + ".generation." + usage;
                try {
                    GenerationRoute route = route(settings, config.engine());
                    ollama.requireLocal(route);
                    own.put(usage, route);
                } catch (IllegalArgumentException | IllegalStateException refused) {
                    throw new IllegalStateException(prefix + ": " + refused.getMessage(), refused);
                }
            });
            routes.put(alias, own);
        });
        try {
            return new GenerationRoutes(routes);
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException("heimdall.clients.<alias>.generation.<usage>: " + refused.getMessage(), refused);
        }
    }

    /** A manifest brings its own bounds; a base model takes those of the engine unless the usage sets its own. */
    private static GenerationRoute route(GatewayConfig.Usage usage, GatewayConfig.Engine engine) {
        boolean ownBounds = usage.contextTokens().isPresent() || usage.outputTokens().isPresent();
        if (usage.model().isPresent() == usage.profileManifest().isPresent()) {
            throw new IllegalStateException("exactly one of .model and .profile-manifest is required");
        }
        if (usage.profileManifest().isPresent() && ownBounds) {
            throw new IllegalStateException(".context-tokens and .output-tokens come from the manifest and cannot be set with it");
        }
        return usage.profileManifest().map(manifest -> GenerationRoute.of(ManifestReader.read(Path.of(manifest))))
                .orElseGet(() -> GenerationRoute.base(usage.model().orElseThrow(),
                        usage.contextTokens().orElse(engine.contextTokens()), usage.outputTokens().orElse(engine.outputTokens())));
    }

    @Produces
    @Singleton
    GenerateUseCase generate(ClientPolicy clients, GenerationRoutes routes, Admitter admitter, GenerationPort port) {
        return new GenerateUseCase(clients, routes, admitter, port);
    }

    /** Refuses at start-up an unreadable vector policy or engine address; an absent policy refuses every vector request. */
    @Produces
    @Singleton
    EmbedUseCase embed(GatewayConfig config, ClientPolicy clients, Admitter admitter, ObjectMapper json) {
        GatewayConfig.Engine engine = config.engine();
        Optional<EmbedUseCase.Engine> approved = config.vectors().map(vectors -> {
            VectorPolicy policy = new VectorPolicy(vectors.model(), vectors.referenceVersion(),
                    vectors.equivalentVersions().orElse(Set.of()));
            Set<String> hosts = engine.allowedHosts().orElse(Set.of());
            return new EmbedUseCase.Engine(policy, new OllamaEmbeddings(new OllamaEmbeddings.Settings(engine.url(), hosts, policy.model()), json));
        });
        return new EmbedUseCase(clients, admitter, approved);
    }

    @Produces
    @Singleton
    Availability availability(InferencePort inference, ModelKeeper keeper, EmbedUseCase vectors, GenerationRoutes routes) {
        return new Availability(inference, keeper, vectors, routes);
    }
}
