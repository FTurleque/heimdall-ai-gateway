package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.heimdall.gateway.watchtower.ManifestReader;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Assembles the plain Java objects from the configuration. */
public class GatewayFactory {

    @Produces
    @Singleton
    AdmissionGate admissionGate(GatewayConfig config) {
        return new AdmissionGate(config.admission().active(), config.admission().queued());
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

    @Produces
    @Singleton
    SummarizeUseCase summarize(GatewayConfig config, AdmissionGate gate, InferencePort inference) {
        Map<String, Client> clients = new HashMap<>();
        config.clients().forEach((alias, application) -> {
            if (clients.put(application.token(), new Client(alias, application.operations())) != null) {
                throw new IllegalStateException("Client " + alias + " shares its token with another client");
            }
        });
        return new SummarizeUseCase(new ClientPolicy(clients), gate, inference, config.admission().maxWait(),
                config.admission().maxTotal());
    }
}
