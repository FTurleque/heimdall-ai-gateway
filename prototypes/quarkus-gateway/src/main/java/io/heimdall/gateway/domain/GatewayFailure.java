package io.heimdall.gateway.domain;

import java.io.Serial;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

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
    /** Seconds before the same request can be admitted, one at least, or 0 when they are not known. */
    private final long retryAfterSeconds;
    /** Client refused at its authorisation, or null. */
    private final transient Recognised recognised;

    public GatewayFailure(Code code) {
        this(code, -1, 0, null);
    }

    /** Failure that designates the text at {@code textIndex} of a batch, counted from zero. */
    public GatewayFailure(Code code, int textIndex) {
        this(code, textIndex, 0, null);
    }

    /** Refusal of a client whose token is known: it is for the log of the server, never for the answer. */
    public GatewayFailure(Code code, Recognised recognised) {
        this(code, -1, 0, recognised);
    }

    private GatewayFailure(Code code, int textIndex, long retryAfterSeconds, Recognised recognised) {
        super(code.name(), null, false, false);
        this.code = code;
        this.textIndex = textIndex;
        this.retryAfterSeconds = retryAfterSeconds;
        this.recognised = recognised;
    }

    /** Refusal of an application whose hour stays open for {@code retryAfterSeconds} more. */
    public static GatewayFailure quotaExhausted(long retryAfterSeconds) {
        return new GatewayFailure(Code.QUOTA_EXHAUSTED, -1, retryAfterSeconds, null);
    }

    public Code code() {
        return code;
    }

    /** Position of the text at fault, empty when the failure designates none. */
    public OptionalInt textIndex() {
        return textIndex < 0 ? OptionalInt.empty() : OptionalInt.of(textIndex);
    }

    /** Seconds before the same request can be admitted, empty when the failure does not know them. */
    public OptionalLong retryAfterSeconds() {
        return retryAfterSeconds == 0 ? OptionalLong.empty() : OptionalLong.of(retryAfterSeconds);
    }

    /** Client refused at its authorisation, empty for any other failure. */
    public Optional<Recognised> recognised() {
        return Optional.ofNullable(recognised);
    }
}
