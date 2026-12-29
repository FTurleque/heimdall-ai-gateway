package io.heimdall.gateway;

import io.heimdall.gateway.domain.EngineVersion;
import io.heimdall.gateway.domain.InstructionCounts;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ProfileStatus;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.domain.VectorProfile;
import java.util.Optional;
import java.util.OptionalInt;

/** Synthetic published profiles, qualified with the digest of {@link FakeEngine}. */
public final class TestProfiles {

    /** Digest the synthetic manifests of {@code profiles/} declare: the one the simulated engine lists. */
    public static final String DIGEST = "0a109f422b47e3a30ba2b10eca18548e944e8a23073ee3f3e947efcf3c45e59f";

    /** Counts of an engine that never counted any instruction. */
    public static final InstructionCounts NO_COUNTS = new InstructionCounts() {
        @Override
        public OptionalInt tokens(ModelProfile profile) {
            return OptionalInt.empty();
        }

        @Override
        public void request(ModelProfile profile) {
            // Nothing measures here.
        }
    };

    private TestProfiles() {
    }

    /** @param minimumVersion {@code null} when the manifest declares none */
    static VectorProfile embedding(int dimension, String minimumVersion) {
        return new VectorProfile("essai-vecteurs", "0.1.0", "embed:latest", dimension, new ModelProfile.Qualification(
                ProfileStatus.EXPERIMENTAL, Optional.of(DIGEST), Optional.ofNullable(minimumVersion).flatMap(EngineVersion::parse)));
    }

    /** Profile that carries its own instruction, with a full digest and no minimum version. */
    static ModelProfile embedded(String id, String model, int contextTokens, int outputTokens) {
        return published(id, model, PromptStrategy.EMBEDDED, contextTokens, outputTokens, null);
    }

    /** @param minimumVersion {@code null} when the manifest declares none */
    public static ModelProfile published(String id, String model, PromptStrategy strategy, int contextTokens, int outputTokens,
            String minimumVersion) {
        return new ModelProfile(id, "0.1.0", model, new RuntimeRule(strategy, contextTokens, outputTokens), Optional.of(new ModelProfile.Qualification(
                ProfileStatus.EXPERIMENTAL, Optional.of(DIGEST), Optional.ofNullable(minimumVersion).flatMap(EngineVersion::parse))));
    }
}
