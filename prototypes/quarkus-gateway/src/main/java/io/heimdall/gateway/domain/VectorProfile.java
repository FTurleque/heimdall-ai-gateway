package io.heimdall.gateway.domain;

import io.heimdall.gateway.domain.ModelProfile.Qualification;
import java.util.Set;

/**
 * Embedding profile published by JARVIS Watchtower: the model of the vectors, their dimension and what it was qualified
 * with (ARCH-013). It generates no text, so it has neither a prompt strategy nor token bounds.
 *
 * @param id profile identifier
 * @param version profile version
 * @param model runtime name in the engine
 * @param dimension size of every vector of the model
 * @param qualification status, runtime digest and oldest engine the manifest declares
 */
public record VectorProfile(String id, String version, String model, int dimension, Qualification qualification) {

    /** Prefix every {@link EngineIdentity} gives to a digest; a manifest declares the digest without it. */
    private static final String ALGORITHM = "sha256:";

    public VectorProfile {
        if (id == null || id.isBlank() || version == null || version.isBlank() || model == null || model.isBlank() || dimension <= 0
                || qualification == null) {
            throw new IllegalArgumentException("Incomplete vector profile");
        }
    }

    /**
     * Refuses a profile whose status the server does not admit (PID-01).
     *
     * @throws IllegalStateException naming the profile and its status
     */
    public void requireAdmitted(Set<ProfileStatus> admitted) {
        qualification.requireAdmitted(admitted, id, version);
    }

    /** Compares the engine and the model it holds with the ones the profile was qualified with (PID-02, PID-03). */
    public RuntimeStates.State state(EngineIdentity identity) {
        if (!qualification.runsDigest(identity.modelDigest().substring(ALGORITHM.length()))) {
            return RuntimeStates.State.ANOTHER_DIGEST;
        }
        return qualification.runsEngine(identity.version()) ? RuntimeStates.State.CONFORMING : RuntimeStates.State.ENGINE_TOO_OLD;
    }
}
