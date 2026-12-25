package io.heimdall.gateway.domain;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Model the server calls for one usage of one application, the owner of its system instruction and its bounds.
 *
 * @param model runtime name in the engine
 * @param strategy owner of the system instruction (ARCH-005)
 * @param contextTokens context size of the runtime
 * @param outputTokens tokens reserved for the answer
 */
public record GenerationRoute(String model, PromptStrategy strategy, int contextTokens, int outputTokens) {

    /** Margin for the chat template around the messages. */
    static final int TEMPLATE_TOKENS = 64;

    public GenerationRoute {
        if (model == null || model.isBlank() || strategy == null || outputTokens <= 0 || outputTokens >= contextTokens) {
            throw new IllegalArgumentException("A model, a prompt strategy and an output bound below the context are required");
        }
    }

    /** A base model called directly runs the instruction of the application. */
    public static GenerationRoute base(String model, int contextTokens, int outputTokens) {
        return new GenerationRoute(model, PromptStrategy.INJECTED, contextTokens, outputTokens);
    }

    /** A published profile brings its model, its strategy and the bounds it was qualified with. */
    public static GenerationRoute of(ModelProfile profile) {
        return new GenerationRoute(profile.model(), profile.strategy(), profile.contextTokens(), profile.outputTokens());
    }

    /**
     * Refuses, before any admission, a request the route cannot serve.
     *
     * @throws GatewayFailure INVALID_INPUT for a blank text or instruction, for an instruction and a text above
     *         {@link InputText#MAX_LENGTH} code points together, and for an instruction that contradicts the strategy;
     *         CONTEXT_LIMIT when they may exceed the context
     */
    public void accept(GenerationRequest request) {
        String instruction = request.instruction();
        String text = request.text();
        if (!InputText.accepts(text) || instruction != null && !InputText.accepts(instruction)
                || codePoints(text) + codePoints(instruction) > InputText.MAX_LENGTH) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        if ((instruction != null) != (strategy == PromptStrategy.INJECTED)) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        requireRoom(request, 0);
    }

    /**
     * Refuses a request that may exceed the context. A token covers at least one UTF-8 byte: the byte count is a
     * proven upper bound.
     *
     * @param runtimeInstructionBytes UTF-8 length of the instruction the runtime carries, 0 when it carries none
     * @throws GatewayFailure CONTEXT_LIMIT
     */
    public void requireRoom(GenerationRequest request, int runtimeInstructionBytes) {
        long upperBound = (long) utf8Length(request.instruction()) + utf8Length(request.text()) + runtimeInstructionBytes
                + TEMPLATE_TOKENS + outputTokens;
        if (upperBound > contextTokens) {
            throw new GatewayFailure(GatewayFailure.Code.CONTEXT_LIMIT);
        }
    }

    /** Messages of one request: the instruction of the application travels only when the runtime carries none. */
    public List<ChatMessage> messages(GenerationRequest request) {
        ChatMessage text = new ChatMessage(ChatMessage.USER, request.text());
        return strategy == PromptStrategy.EMBEDDED ? List.of(text)
                : List.of(new ChatMessage(ChatMessage.SYSTEM, request.instruction()), text);
    }

    /** A profile with its own instruction runs with the generation parameters it was qualified with. */
    public boolean sendsOptions() {
        return strategy == PromptStrategy.INJECTED;
    }

    /** An EMBEDDED runtime carries its instruction; an INJECTED one carries none. */
    public boolean acceptsRuntime(boolean carriesInstruction) {
        return carriesInstruction == (strategy == PromptStrategy.EMBEDDED);
    }

    private static int codePoints(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }

    private static int utf8Length(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }
}
