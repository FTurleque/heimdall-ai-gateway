package io.heimdall.client;

import java.time.Duration;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/** The gateway answered with an error of the contract: the request is over, and its code says why. */
public final class HeimdallRefusal extends HeimdallException {

    private static final long serialVersionUID = 1L;

    private final ErrorCode code;
    private final UUID requestId;
    private final Integer textIndex;
    private final Duration retryAfter;

    HeimdallRefusal(ErrorCode code, UUID requestId, Integer textIndex, Duration retryAfter) {
        super("The gateway answered " + code);
        this.code = code;
        this.requestId = requestId;
        this.textIndex = textIndex;
        this.retryAfter = retryAfter;
    }

    public ErrorCode code() {
        return code;
    }

    /** Identifier to quote to the operator, empty when the server cut the request before it gave one. */
    public Optional<UUID> requestId() {
        return Optional.ofNullable(requestId);
    }

    /** Position, from zero, of the first text above the context of the vector model. */
    public OptionalInt textIndex() {
        return textIndex == null ? OptionalInt.empty() : OptionalInt.of(textIndex);
    }

    /**
     * Time left before the hour of the application ends, on {@link ErrorCode#QUOTA_EXHAUSTED}: send nothing before. Empty
     * on any other code, {@link ErrorCode#BUSY} included, because the length of a saturation is not known.
     */
    public Optional<Duration> retryAfter() {
        return Optional.ofNullable(retryAfter);
    }
}
