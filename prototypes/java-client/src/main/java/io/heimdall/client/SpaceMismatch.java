package io.heimdall.client;

/** The vectors received belong to another space than the one the application expects. They are not handed over. */
public final class SpaceMismatch extends HeimdallException {

    private static final long serialVersionUID = 1L;

    private final String expected;
    private final String received;

    SpaceMismatch(String expected, String received) {
        super("Vector space " + received + " received, " + expected + " expected");
        this.expected = expected;
        this.received = received;
    }

    /** Signature identifier the application expects. */
    public String expected() {
        return expected;
    }

    /** Signature identifier of the answer. */
    public String received() {
        return received;
    }
}
