package io.heimdall.client;

/**
 * Why an operation gave no result. An application treats every kind as an absent answer; the kind tells what happened to
 * the request. Messages hold neither token nor text, and no cause is attached: a parser or transport message may quote one.
 */
public abstract sealed class HeimdallException extends RuntimeException
        permits HeimdallRefusal, GatewayUnreachable, UnknownOutcome, UnexpectedAnswer, SpaceMismatch {

    private static final long serialVersionUID = 1L;

    HeimdallException(String message) {
        super(message);
    }
}
