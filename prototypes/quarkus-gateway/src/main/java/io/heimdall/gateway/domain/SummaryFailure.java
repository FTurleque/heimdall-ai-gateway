package io.heimdall.gateway.domain;

import java.io.Serial;

/** Refusal or failure of a summary, reduced to a stable code that carries no request content. */
public final class SummaryFailure extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Codes published by the contract. */
    public enum Code {
        INVALID_INPUT, UNAUTHENTICATED, FORBIDDEN, TOO_LARGE, UNSUPPORTED_MEDIA, CONTEXT_LIMIT, BUSY, BAD_RESPONSE,
        UNAVAILABLE, TIMEOUT
    }

    private final Code code;

    public SummaryFailure(Code code) {
        super(code.name(), null, false, false);
        this.code = code;
    }

    public Code code() {
        return code;
    }
}
