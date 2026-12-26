package io.heimdall.client;

/**
 * An answer outside the contract this client knows: another server, another version, a code it does not hold, or a body it
 * cannot read. Nothing of the body is kept.
 */
public final class UnexpectedAnswer extends HeimdallException {

    private static final long serialVersionUID = 1L;

    private final int status;

    UnexpectedAnswer(int status) {
        super("The answer does not follow the contract (HTTP " + status + ")");
        this.status = status;
    }

    /** HTTP status received. */
    public int status() {
        return status;
    }
}
