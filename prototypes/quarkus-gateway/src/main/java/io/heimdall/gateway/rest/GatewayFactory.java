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
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.SummaryPrompt;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.heimdall.gateway.ollama.OllamaEmbeddings;
import io.heimdall.gateway.ollama.OllamaInstructionProbe;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/** Assembles the plain Java objects from the configuration. */
public class GatewayFactory {

    /** Key of {@link GatewayConfig.Engine#messageTemplate()}. */
    private static final String MESSAGE_TEMPLATE = "heimdall.engine.message-template";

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

    @Produces
    @Singleton
    ModelProfile modelProfile(GatewayConfig config) {
        return ProfileSettings.summary(config);
    }

    /**
     * One adapter for the summary and the generation: both reach the same engine. Refuses at start-up a template that does
     * not put the text between the tags the service neutralises (INJ-05).
     */
    @Produces
    @Singleton
    OllamaAdapter ollama(GatewayConfig config, ModelProfile profile, ObjectMapper json, InstructionMeter instructions) {
        GatewayConfig.Engine engine = config.engine();
        return new OllamaAdapter(new OllamaAdapter.Settings(engine.url(), engine.allowedHosts().orElse(Set.of()), profile,
                engine.instruction(), summaryPrompt(engine), engine.seed(), engine.keepAlive()), json, instructions);
    }

    private static SummaryPrompt summaryPrompt(GatewayConfig.Engine engine) {
        try {
            return new SummaryPrompt(engine.messageTemplate());
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(MESSAGE_TEMPLATE + ": " + refused.getMessage(), refused);
        }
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

    @Produces
    @Singleton
    ClientPolicy clientPolicy(GatewayConfig config) {
        return ClientSettings.policy(config);
    }

    @Produces
    @Singleton
    SummarizeUseCase summarize(ClientPolicy clients, Admitter admitter, InferencePort inference) {
        return new SummarizeUseCase(clients, admitter, inference);
    }

    @Produces
    @Singleton
    GenerationRoutes generationRoutes(GatewayConfig config, OllamaAdapter ollama) {
        return UsageSettings.routes(config, ollama::requireLocal);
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
            VectorPolicy policy = ProfileSettings.vectors(vectors, config);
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
