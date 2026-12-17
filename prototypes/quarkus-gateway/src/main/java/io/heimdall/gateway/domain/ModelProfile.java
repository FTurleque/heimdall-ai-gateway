package io.heimdall.gateway.domain;

import java.util.List;

/**
 * Model an operation calls, the owner of its system instruction and the bounds it was qualified with.
 *
 * @param id profile identifier, or the model name for a base model
 * @param version profile version, {@value #BASE_VERSION} for a base model
 * @param model runtime name in the engine
 * @param strategy owner of the system instruction
 * @param contextTokens context size of the runtime
 * @param outputTokens tokens reserved for the answer
 */
public record ModelProfile(String id, String version, String model, PromptStrategy strategy, int contextTokens,
        int outputTokens) {

    /** Version of a model called directly, outside any profile. */
    public static final String BASE_VERSION = "base";

    public ModelProfile {
        if (blank(id) || blank(version) || blank(model) || strategy == null || outputTokens <= 0
                || outputTokens >= contextTokens) {
            throw new IllegalArgumentException("Incomplete model profile");
        }
    }

    /** A base model called directly runs the instruction of the operation. */
    public static ModelProfile base(String model, int contextTokens, int outputTokens) {
        return new ModelProfile(model, BASE_VERSION, model, PromptStrategy.INJECTED, contextTokens, outputTokens);
    }

    /**
     * Refuses a second owner of the instruction (PRS-04). The message names the operation and the profile, never the
     * instruction.
     *
     * @param instructionSet whether the operation configures an instruction
     */
    public void requireInstructionOwner(String operation, boolean instructionSet) {
        if (instructionSet != (strategy == PromptStrategy.INJECTED)) {
            throw new IllegalStateException("Operation " + operation + (instructionSet ? " sets" : " lacks")
                    + " an instruction for the " + strategy + " profile " + id);
        }
    }

    /** Messages of one request: the instruction travels only when the service owns it (PRS-02, PRS-03). */
    public List<ChatMessage> messages(String instruction, String user) {
        ChatMessage text = new ChatMessage(ChatMessage.USER, user);
        return strategy == PromptStrategy.EMBEDDED ? List.of(text) : List.of(new ChatMessage(ChatMessage.SYSTEM, instruction), text);
    }

    /** A profile with its own instruction runs with the generation parameters Watchtower qualified (PRS-07). */
    public boolean sendsOptions() {
        return strategy == PromptStrategy.INJECTED;
    }

    /** An EMBEDDED runtime carries its instruction; an INJECTED one carries none. */
    public boolean acceptsRuntime(boolean carriesInstruction) {
        return carriesInstruction == (strategy == PromptStrategy.EMBEDDED);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
