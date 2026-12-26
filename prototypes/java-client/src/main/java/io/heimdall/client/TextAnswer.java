package io.heimdall.client;

import java.util.Optional;
import java.util.UUID;

/**
 * Complete output in text.
 *
 * @param profile published profile that served the request, {@code id@version}; empty for a base model
 */
public record TextAnswer(UUID requestId, String text, Optional<String> profile) {

    /** Leaves the text out: it is a business content. */
    @Override
    public String toString() {
        return "TextAnswer[requestId=" + requestId + ", profile=" + profile.orElse("-") + "]";
    }
}
