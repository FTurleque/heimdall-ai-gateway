package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ProfileStatus;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.domain.VectorProfile;
import io.heimdall.gateway.watchtower.ManifestReader;
import java.nio.file.Path;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Reads from the configuration the model each operation calls, a base model or a published profile whose status the server
 * admits. A refusal names its key.
 */
final class ProfileSettings {

    /** Key of {@link GatewayConfig.Profiles#admittedStatuses()}. */
    private static final String ADMITTED_STATUSES = "heimdall.profiles.admitted-statuses";
    private static final String VECTOR_MODEL = "heimdall.vectors.model";
    private static final String VECTOR_MANIFEST = "heimdall.vectors.profile-manifest";

    private ProfileSettings() {
    }

    /**
     * Refuses at start-up an invalid manifest (PRS-01), a profile whose status is not admitted (PID-01) and a second owner
     * of the instruction (PRS-04).
     */
    static ModelProfile summary(GatewayConfig config) {
        admittedStatuses(config);
        GatewayConfig.Engine engine = config.engine();
        ModelProfile profile = engine.profileManifest().map(manifest -> summaryProfile(manifest, config))
                .orElseGet(() -> ModelProfile.base(engine.model(), engine.contextTokens(), engine.outputTokens()));
        profile.requireInstructionOwner(SummarizeUseCase.OPERATION, engine.instruction().isPresent());
        return profile;
    }

    private static ModelProfile summaryProfile(String manifest, GatewayConfig config) {
        try {
            return served(manifest, config);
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

    /** Profile that generates text, from a manifest the server serves. */
    static ModelProfile served(String manifest, GatewayConfig config) {
        return published(manifest, config, ManifestReader::readServed, ModelProfile::requireAdmitted);
    }

    /** Refuses a policy that names neither a model nor a manifest, or both, and a manifest the server does not serve (VEC-11, VEC-12). */
    static VectorPolicy vectors(GatewayConfig.Vectors vectors, GatewayConfig config) {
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
}
