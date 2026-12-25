package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.heimdall.gateway.ollama.OllamaEmbeddings;
import io.heimdall.gateway.watchtower.ManifestReader;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import java.util.HashMap;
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

    /** One instance for every operation: they share the queue and the quota of an application. */
    @Produces
    @Singleton
    Admitter admitter(GatewayConfig config, AdmissionGate gate) {
        return new Admitter(gate, new ClientQuota(System::nanoTime), config.admission().maxWait(), config.admission().maxTotal());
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

    @Produces
    @Singleton
    InferencePort inference(GatewayConfig config, ModelProfile profile, ObjectMapper json) {
        GatewayConfig.Engine engine = config.engine();
        return new OllamaAdapter(new OllamaAdapter.Settings(engine.url(), engine.allowedHosts().orElse(Set.of()), profile,
                engine.instruction(), engine.messageTemplate(), engine.seed(), engine.keepAlive(), engine.loadTimeout()), json);
    }

    @Produces
    @Singleton
    ModelKeeper modelKeeper(GatewayConfig config, AdmissionGate gate, InferencePort inference) {
        return new ModelKeeper(inference, gate, config.engine().refreshPeriod(), config.engine().loadTimeout());
    }

    /** Refuses at start-up meaningless limits, common ones included, and a token shared by two clients. */
    @Produces
    @Singleton
    ClientPolicy clientPolicy(GatewayConfig config) {
        ClientLimits common = limits("heimdall.admission", config.admission().queued(), config.admission().hourlyQuota());
        Map<String, Client> clients = new HashMap<>();
        config.clients().forEach((alias, application) -> {
            ClientLimits own = limits("heimdall.clients." + alias, application.queued().orElse(common.queued()),
                    application.hourlyQuota().orElse(common.hourlyQuota()));
            if (clients.put(application.token(), new Client(alias, application.operations(), own)) != null) {
                throw new IllegalStateException("Client " + alias + " shares its token with another client");
            }
        });
        return new ClientPolicy(clients);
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
}
