package io.heimdall.gateway.domain;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Server policy of the vector operation: the model it calls and the engine versions whose vectors are equivalent.
 *
 * @param model name of the model in the engine
 * @param referenceVersion engine version that names the space
 * @param equivalentVersions other engine versions qualified as giving the same space as the reference
 */
public record VectorPolicy(String model, String referenceVersion, Set<String> equivalentVersions) {

    /** Characters an engine version may hold in the signature. */
    static final Pattern VERSION = Pattern.compile("[0-9A-Za-z.+-]{1,60}");

    public VectorPolicy {
        if (model == null || model.isBlank() || referenceVersion == null || !VERSION.matcher(referenceVersion).matches()
                || equivalentVersions.stream().anyMatch(version -> !VERSION.matcher(version).matches())) {
            throw new IllegalArgumentException("Incomplete vector policy");
        }
        equivalentVersions = Set.copyOf(equivalentVersions);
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
