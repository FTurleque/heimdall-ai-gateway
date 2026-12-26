package io.heimdall.client;

import java.util.Arrays;
import java.util.Optional;

/** Stable error codes of the contract, common to every operation. */
public enum ErrorCode {
    INVALID_INPUT, UNAUTHENTICATED, FORBIDDEN, TOO_LARGE, UNSUPPORTED_MEDIA, CONTEXT_LIMIT, QUOTA_EXHAUSTED, BUSY,
    BAD_RESPONSE, UNAVAILABLE, TIMEOUT;

    /** Code of that name, empty for a name this version of the contract does not hold. */
    static Optional<ErrorCode> of(String name) {
        return Arrays.stream(values()).filter(code -> code.name().equals(name)).findFirst();
    }
}
