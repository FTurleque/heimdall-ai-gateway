package io.heimdall.client;

import java.util.regex.Pattern;

/**
 * Vector space an application expects. Every request for vectors states one, so that a changed space is never accepted by
 * omission.
 */
public final class ExpectedSpace {

    private static final Pattern IDENTIFIER = Pattern.compile("sha256:[0-9a-f]{64}");
    private static final ExpectedSpace FIRST_READING = new ExpectedSpace(null);

    private final String signatureId;

    private ExpectedSpace(String signatureId) {
        this.signatureId = signatureId;
    }

    /**
     * Space of an existing index.
     *
     * @param signatureId {@code signature.id} stored with the index
     */
    public static ExpectedSpace known(String signatureId) {
        if (signatureId == null || !isIdentifier(signatureId)) {
            throw new IllegalArgumentException("A signature identifier is sha256: followed by 64 hexadecimal digits");
        }
        return new ExpectedSpace(signatureId);
    }

    /** No index exists yet: the identifier received becomes the one to store with it. */
    public static ExpectedSpace firstReading() {
        return FIRST_READING;
    }

    static boolean isIdentifier(String value) {
        return IDENTIFIER.matcher(value).matches();
    }

    /** @throws SpaceMismatch when the application expects another identifier */
    void require(String received) {
        if (signatureId != null && !signatureId.equals(received)) {
            throw new SpaceMismatch(signatureId, received);
        }
    }

    @Override
    public String toString() {
        return signatureId == null ? "ExpectedSpace[first reading]" : "ExpectedSpace[" + signatureId + "]";
    }
}
