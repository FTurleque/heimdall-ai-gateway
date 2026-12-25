package io.heimdall.gateway.domain;

import java.io.Serial;
import java.util.Optional;
import java.util.OptionalInt;

/** Refusal or failure of an operation, reduced to a stable code that carries no request content. */
public final class GatewayFailure extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Codes published by the contract. */
    public enum Code {
        INVALID_INPUT, UNAUTHENTICATED, FORBIDDEN, TOO_LARGE, UNSUPPORTED_MEDIA, CONTEXT_LIMIT, QUOTA_EXHAUSTED, BUSY,
        BAD_RESPONSE, UNAVAILABLE, TIMEOUT
    }

    private final Code code;
    /** Position of the text at fault in a batch, or -1. */
    private final int textIndex;
    /** Client refused at its authorisation, or null. */
    private final transient Recognised recognised;

    public GatewayFailure(Code code) {
        this(code, -1, null);
    }

    /** Failure that designates the text at {@code textIndex} of a batch, counted from zero. */
    public GatewayFailure(Code code, int textIndex) {
        this(code, textIndex, null);
    }

    /** Refusal of a client whose token is known: it is for the log of the server, never for the answer. */
    public GatewayFailure(Code code, Recognised recognised) {
        this(code, -1, recognised);
    }

    private GatewayFailure(Code code, int textIndex, Recognised recognised) {
        super(code.name(), null, false, false);
        this.code = code;
        this.textIndex = textIndex;
        this.recognised = recognised;
    }

    public Code code() {
        return code;
    }

    /** Position of the text at fault, empty when the failure designates none. */
    public OptionalInt textIndex() {
        return textIndex < 0 ? OptionalInt.empty() : OptionalInt.of(textIndex);
    }

    /** Client refused at its authorisation, empty for any other failure. */
    public Optional<Recognised> recognised() {
        return Optional.ofNullable(recognised);
    }
}
