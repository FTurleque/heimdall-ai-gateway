package io.heimdall.client;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import java.util.UUID;

/**
 * Complete output as an object that follows the response schema of the request.
 *
 * @param profile published profile that served the request, {@code id@version}; empty for a base model
 */
public record StructuredAnswer(UUID requestId, JsonNode output, Optional<String> profile) {

    /** Leaves the output out: it is a business content. */
    @Override
    public String toString() {
        return "StructuredAnswer[requestId=" + requestId + ", profile=" + profile.orElse("-") + "]";
    }
}
