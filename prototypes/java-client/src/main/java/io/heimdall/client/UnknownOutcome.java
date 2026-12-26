package io.heimdall.client;

/**
 * The request may have been served, and no complete answer came: the connection broke, the time ran out, or a stream
 * closed without its final event. Sending the request again could run it twice, so the client never does.
 */
public final class UnknownOutcome extends HeimdallException {

    private static final long serialVersionUID = 1L;

    static final String LATE = "No complete answer in time; the outcome is unknown";
    static final String BROKEN = "The connection broke before a complete answer; the outcome is unknown";
    static final String UNFINISHED = "The stream closed without its final event; the output is incomplete";

    UnknownOutcome(String message) {
        super(message);
    }
}
