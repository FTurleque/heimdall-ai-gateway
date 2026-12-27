package io.heimdall.gateway.domain;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Server policy of the vector operation: the model it calls and the engine versions whose vectors are equivalent.
 *
 * @param model name of the model in the engine
 * @param referenceVersion engine version that names the space
 * @param equivalentVersions other engine versions qualified as giving the same space as the reference
 * @param profile published profile the model comes from, empty when the server names the model itself
 */
public record VectorPolicy(String model, String referenceVersion, Set<String> equivalentVersions, Optional<VectorProfile> profile) {

    /** Characters an engine version may hold in the signature. */
    static final Pattern VERSION = Pattern.compile("[0-9A-Za-z.+-]{1,60}");

    public VectorPolicy {
        if (model == null || model.isBlank() || referenceVersion == null || !VERSION.matcher(referenceVersion).matches()
                || equivalentVersions.stream().anyMatch(version -> !VERSION.matcher(version).matches())
                || profile.isPresent() && !profile.get().model().equals(model)) {
            throw new IllegalArgumentException("Incomplete vector policy");
        }
        equivalentVersions = Set.copyOf(equivalentVersions);
    }

    /** Policy that names a model: neither its digest nor its dimension is known beforehand. */
    public static VectorPolicy base(String model, String referenceVersion, Set<String> equivalentVersions) {
        return new VectorPolicy(model, referenceVersion, equivalentVersions, Optional.empty());
    }

    /** Policy that takes its model from a published profile (VEC-11). */
    public static VectorPolicy of(VectorProfile profile, String referenceVersion, Set<String> equivalentVersions) {
        return new VectorPolicy(profile.model(), referenceVersion, equivalentVersions, Optional.of(profile));
    }

    /** Dimension the profile declares, empty when the server names the model itself (VEC-10). */
    public OptionalInt dimension() {
        return profile.map(declared -> OptionalInt.of(declared.dimension())).orElse(OptionalInt.empty());
    }

    /**
     * Name of the engine in the signature: the reference version for an equivalent one, its own version otherwise, so
     * that an unqualified engine changes the signature.
     */
    public String engine(EngineIdentity identity) {
        boolean equivalent = referenceVersion.equals(identity.version()) || equivalentVersions.contains(identity.version());
        return identity.product() + "/" + (equivalent ? referenceVersion : identity.version());
    }
}
