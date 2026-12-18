package io.heimdall.gateway.domain;

import java.util.regex.Pattern;

/**
 * What an engine states about itself and about the model it runs.
 *
 * @param product engine product, lower case
 * @param version engine version
 * @param modelDigest {@code sha256:} digest of the manifest of the model, not its name
 */
public record EngineIdentity(String product, String version, String modelDigest) {

    private static final Pattern PRODUCT = Pattern.compile("[a-z0-9-]+");
    private static final Pattern DIGEST = Pattern.compile("sha256:[0-9a-f]{64}");

    public EngineIdentity {
        if (product == null || !PRODUCT.matcher(product).matches() || version == null
                || !VectorPolicy.VERSION.matcher(version).matches() || modelDigest == null
                || !DIGEST.matcher(modelDigest).matches()) {
            throw new IllegalArgumentException("Unreadable engine identity");
        }
    }
}
