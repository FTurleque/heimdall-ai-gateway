package io.heimdall.gateway.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Identity of a vector space. Two vectors compare only when their identifiers are equal.
 *
 * @param id digest of the six composed fields
 * @param format version of the composition
 * @param model {@code sha256:} digest of the manifest of the model
 * @param dimension size of a vector
 * @param normalization norm the vectors carry
 * @param preparation what the service does to a text before the engine
 * @param engine reference version of the engine
 */
public record VectorSignature(String id, int format, String model, int dimension, String normalization, String preparation,
        String engine) {

    public static final int FORMAT = 1;
    public static final String NORMALIZATION = "l2";
    /** No prefix, no trimming, no Unicode normalisation. */
    public static final String PREPARATION = "raw-1";

    private static final Pattern MODEL = Pattern.compile("sha256:[0-9a-f]{64}");
    private static final Pattern ENGINE = Pattern.compile("[a-z0-9-]+/[0-9A-Za-z.+-]+");
    private static final int MAX_ENGINE_LENGTH = 80;

    /** Composes the signature of a space, and its identifier from the fields in the fixed order of the contract. */
    public static VectorSignature of(String model, int dimension, String engine) {
        if (model == null || !MODEL.matcher(model).matches() || dimension < 1 || engine == null
                || engine.length() > MAX_ENGINE_LENGTH || !ENGINE.matcher(engine).matches()) {
            throw new IllegalArgumentException("Fields outside the signature contract");
        }
        String composed = "format=" + FORMAT + "\nmodel=" + model + "\ndimension=" + dimension + "\nnormalization=" + NORMALIZATION
                + "\npreparation=" + PREPARATION + "\nengine=" + engine + "\n";
        return new VectorSignature("sha256:" + sha256(composed), FORMAT, model, dimension, NORMALIZATION, PREPARATION, engine);
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }
}
