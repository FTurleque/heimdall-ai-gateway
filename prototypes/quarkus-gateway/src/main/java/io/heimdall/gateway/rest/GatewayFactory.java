package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.Availability;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.InstructionMeter;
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
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.ProfileStatus;
import io.heimdall.gateway.domain.TokenRank;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.domain.VectorProfile;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.heimdall.gateway.ollama.OllamaEmbeddings;
import io.heimdall.gateway.ollama.OllamaInstructionProbe;
import io.heimdall.gateway.watchtower.ManifestReader;
import io.smallrye.config.ConfigValue;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Assembles the plain Java objects from the configuration. */
public class GatewayFactory {

    /** Key of {@link GatewayConfig.Generation#maxTotalCeiling()}. */
    static final String MAX_TOTAL_CEILING = "heimdall.generation.max-total-ceiling";
    /** Key of {@link GatewayConfig.Generation#maxOutputLengthCeiling()}. */
    static final String MAX_OUTPUT_LENGTH_CEILING = "heimdall.generation.max-output-length-ceiling";

    /** Key of {@link GatewayConfig.Profiles#admittedStatuses()}. */
    static final String ADMITTED_STATUSES = "heimdall.profiles.admitted-statuses";
    private static final String VECTOR_MODEL = "heimdall.vectors.model";
    private static final String VECTOR_MANIFEST = "heimdall.vectors.profile-manifest";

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
                config.admission().maxTotal(), config.engine().loadTimeout());
    }

    /**
     * Refuses at start-up an invalid manifest (PRS-01), a profile whose status is not admitted (PID-01) and a second owner
     * of the instruction (PRS-04).
     */
    @Produces
    @Singleton
    ModelProfile modelProfile(GatewayConfig config) {
        admittedStatuses(config);
        GatewayConfig.Engine engine = config.engine();
        ModelProfile profile = engine.profileManifest().map(manifest -> summaryProfile(manifest, config))
                .orElseGet(() -> ModelProfile.base(engine.model(), engine.contextTokens(), engine.outputTokens()));
        profile.requireInstructionOwner(SummarizeUseCase.OPERATION, engine.instruction().isPresent());
        return profile;
    }

    private static ModelProfile summaryProfile(String manifest, GatewayConfig config) {
        try {
            return published(manifest, config, ManifestReader::readServed, ModelProfile::requireAdmitted);
        } catch (IllegalStateException refused) {
            throw new IllegalStateException("heimdall.engine.profile-manifest: " + refused.getMessage(), refused);
        }
    }

    /** Reads the manifest of a route. A refusal names the key at fault or the field, never a value of the file. */
    private static <P> P published(String manifest, GatewayConfig config, Function<Path, P> reader, BiConsumer<P, Set<ProfileStatus>> admission) {
        Set<ProfileStatus> admitted = admittedStatuses(config);
        if (admitted.isEmpty()) {
            throw new IllegalStateException("a profile manifest is served only once " + ADMITTED_STATUSES + " names its status");
        }
        P profile = reader.apply(Path.of(manifest));
        try {
            admission.accept(profile, admitted);
        } catch (IllegalStateException refused) {
            throw new IllegalStateException(refused.getMessage() + " by " + ADMITTED_STATUSES, refused);
        }
        return profile;
    }

    /** Statuses the operator admits, none when the key is absent. A meaningless list is refused even without a manifest. */
    private static Set<ProfileStatus> admittedStatuses(GatewayConfig config) {
        try {
            return config.profiles().admittedStatuses().map(ProfileStatus::admitted).orElse(Set.of());
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(ADMITTED_STATUSES + ": " + refused.getMessage(), refused);
        }
    }

    /** One adapter for the summary and the generation: both reach the same engine. */
    @Produces
    @Singleton
    OllamaAdapter ollama(GatewayConfig config, ModelProfile profile, ObjectMapper json, InstructionMeter instructions) {
        GatewayConfig.Engine engine = config.engine();
        return new OllamaAdapter(new OllamaAdapter.Settings(engine.url(), engine.allowedHosts().orElse(Set.of()), profile,
                engine.instruction(), engine.messageTemplate(), engine.seed(), engine.keepAlive()), json, instructions);
    }

    /** One instance for every operation: a profile that serves several of them is counted once. */
    @Produces
    @Singleton
    InstructionMeter instructionMeter(GatewayConfig config, AdmissionGate gate, ObjectMapper json) {
        GatewayConfig.Engine engine = config.engine();
        return new InstructionMeter(new OllamaInstructionProbe(new OllamaInstructionProbe.Settings(engine.url(),
                engine.allowedHosts().orElse(Set.of()), engine.keepAlive()), json), gate, engine.loadTimeout(), engine.refreshPeriod(), System::nanoTime);
    }

    @Produces
    @Singleton
    ModelKeeper modelKeeper(GatewayConfig config, AdmissionGate gate, InferencePort inference, InstructionMeter instructions,
            ModelProfile profile) {
        return new ModelKeeper(inference, gate, config.engine().refreshPeriod(), config.engine().loadTimeout(),
                () -> instructions.awaitCount(profile));
    }

    /**
     * Refuses at start-up the reserved alias, meaningless limits, common ones included, an operation the service does not
     * offer (CFG-02) and a token blank, unresolved, declared twice (JET-03) or too short (JET-05).
     */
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
            Client client = new Client(alias, operations("heimdall.clients." + alias + ".operations", application), own);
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

    /** Rights of an application, none when the key is absent. A misspelt one would only show as a refusal of its requests. */
    private static Set<String> operations(String key, GatewayConfig.Application application) {
        Set<String> declared = application.operations().orElse(Set.of());
        if (declared.isEmpty() && application.declaredOperations().getRawValue() != null) {
            throw new IllegalStateException(key + " names no operation");
        }
        for (String operation : declared) {
            if (!Operations.OFFERED.contains(operation)) {
                throw new IllegalStateException(key + ": \"" + operation + "\" is not an operation of the service");
            }
        }
        return declared;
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
     * both, a manifest whose bounds the configuration repeats or whose status is not admitted (PID-01), a cloud model, a usage outside the form of the contract,
     * and a total time, common or not (CFG-01), or an output length that is not above zero or exceeds the ceiling of the
     * server (BRN-03).
     */
    @Produces
    @Singleton
    GenerationRoutes generationRoutes(GatewayConfig config, OllamaAdapter ollama) {
        requireCeilings(config);
        Map<String, Map<String, GenerationRoute>> routes = new HashMap<>();
        config.clients().forEach((alias, application) -> {
            Map<String, GenerationRoute> own = new HashMap<>();
            application.generation().forEach((usage, settings) -> {
                String prefix = "heimdall.clients." + alias + ".generation." + usage;
                GenerationRoute route;
                try {
                    route = route(settings, config);
                    ollama.requireLocal(route);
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
        if (ceilings.maxOutputLengthCeiling() < GenerationRoute.COMMON_OUTPUT_LENGTH) {
            throw new IllegalStateException(MAX_OUTPUT_LENGTH_CEILING + " (" + ceilings.maxOutputLengthCeiling() + ") must be at least "
                    + GenerationRoute.COMMON_OUTPUT_LENGTH);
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
        return usage.profileManifest().map(manifest -> GenerationRoute.of(published(manifest, config, ManifestReader::readServed, ModelProfile::requireAdmitted),
                        maxTotal, GenerationRoute.COMMON_OUTPUT_LENGTH))
                .orElseGet(() -> GenerationRoute.base(usage.model().orElseThrow(),
                        usage.contextTokens().orElse(engine.contextTokens()), usage.outputTokens().orElse(engine.outputTokens()),
                        maxTotal, GenerationRoute.COMMON_OUTPUT_LENGTH));
    }

    @Produces
    @Singleton
    GenerateUseCase generate(ClientPolicy clients, GenerationRoutes routes, Admitter admitter, GenerationPort port) {
        return new GenerateUseCase(clients, routes, admitter, port);
    }

    /**
     * Refuses at start-up an unreadable vector policy or engine address, a policy that names neither a model nor a manifest,
     * or both, and a manifest the server does not serve (VEC-11, VEC-12); an absent policy refuses every vector request.
     */
    @Produces
    @Singleton
    EmbedUseCase embed(GatewayConfig config, ClientPolicy clients, Admitter admitter, ObjectMapper json) {
        GatewayConfig.Engine engine = config.engine();
        Optional<EmbedUseCase.Engine> approved = config.vectors().map(vectors -> {
            VectorPolicy policy = vectorPolicy(vectors, config);
            Set<String> hosts = engine.allowedHosts().orElse(Set.of());
            return new EmbedUseCase.Engine(policy, new OllamaEmbeddings(new OllamaEmbeddings.Settings(engine.url(), hosts, policy.model()), json));
        });
        return new EmbedUseCase(clients, admitter, approved);
    }

    private static VectorPolicy vectorPolicy(GatewayConfig.Vectors vectors, GatewayConfig config) {
        if (vectors.model().isPresent() == vectors.profileManifest().isPresent()) {
            throw new IllegalStateException("exactly one of " + VECTOR_MODEL + " and " + VECTOR_MANIFEST + " is required");
        }
        Set<String> equivalent = vectors.equivalentVersions().orElse(Set.of());
        return vectors.profileManifest()
                .map(manifest -> VectorPolicy.of(vectorProfile(manifest, config), vectors.referenceVersion(), equivalent))
                .orElseGet(() -> VectorPolicy.base(vectors.model().orElseThrow(), vectors.referenceVersion(), equivalent));
    }

    private static VectorProfile vectorProfile(String manifest, GatewayConfig config) {
        try {
            return published(manifest, config, ManifestReader::readServedEmbedding, VectorProfile::requireAdmitted);
        } catch (IllegalStateException refused) {
            throw new IllegalStateException(VECTOR_MANIFEST + ": " + refused.getMessage(), refused);
        }
    }

    @Produces
    @Singleton
    Availability availability(InferencePort inference, ModelKeeper keeper, EmbedUseCase vectors, GenerationRoutes routes) {
        return new Availability(inference, keeper, vectors, routes);
    }
}
