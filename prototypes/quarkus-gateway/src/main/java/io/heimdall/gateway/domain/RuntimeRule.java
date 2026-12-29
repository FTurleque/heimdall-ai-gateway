package io.heimdall.gateway.domain;

/**
 * How the service calls the runtime of a model, whatever the operation: the owner of the system instruction, and the bounds
 * in tokens (ARCH-005).
 *
 * @param strategy owner of the system instruction
 * @param contextTokens context size of the runtime
 * @param outputTokens tokens reserved for the answer
 */
public record RuntimeRule(PromptStrategy strategy, int contextTokens, int outputTokens) {

    public RuntimeRule {
        if (strategy == null || outputTokens <= 0 || outputTokens >= contextTokens) {
            throw new IllegalArgumentException("A prompt strategy and an output bound above zero and below the context are required");
        }
    }

    /** A runtime with its own instruction runs with the generation parameters Watchtower qualified (PRS-07). */
    public boolean sendsOptions() {
        return strategy == PromptStrategy.INJECTED;
    }

    /** An EMBEDDED runtime carries its instruction; an INJECTED one carries none. */
    public boolean acceptsRuntime(boolean carriesInstruction) {
        return carriesInstruction == (strategy == PromptStrategy.EMBEDDED);
    }
}
