package io.heimdall.gateway.domain;

import java.time.Duration;

/** Has the engine count the tokens of the instruction that the runtime of a profile carries. */
public interface InstructionProbe {

    /**
     * Runs one inference on a fixed text, without any client content.
     *
     * @return tokens of the instruction, of that text and of the chat template around them: an upper bound of the instruction
     * @throws GatewayFailure CONTEXT_LIMIT for an instruction longer than the context, UNAVAILABLE for a runtime that is
     *         not the one of the profile before and after the inference, BAD_RESPONSE for an answer without a count, or TIMEOUT
     * @throws InterruptedException when the caller stops
     */
    int count(ModelProfile profile, Duration remaining) throws InterruptedException;
}
