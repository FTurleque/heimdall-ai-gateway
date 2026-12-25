package io.heimdall.gateway.domain;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Model the server calls for one usage of one application, the owner of its system instruction and its bounds.
 *
 * @param model runtime name in the engine
 * @param strategy owner of the system instruction (ARCH-005)
 * @param contextTokens context size of the runtime
 * @param outputTokens tokens reserved for the answer
 * @param maxTotal time a request of the usage has, from its reception to its last output
 * @param maxOutputLength longest output the application receives, in code points, without the blanks at its edges
 * @param profile published profile the route comes from, empty for a base model
 */
public record GenerationRoute(String model, PromptStrategy strategy, int contextTokens, int outputTokens, Duration maxTotal,
        int maxOutputLength, Optional<ModelProfile> profile) {

    /** Longest output of a usage that declares none, in code points. */
    public static final int COMMON_OUTPUT_LENGTH = 4_000;

    /** Margin for the chat template around an instruction and one turn. */
    static final int TEMPLATE_TOKENS = 64;

    /** Margin for the chat template around each further turn of a conversation. */
    static final int TURN_TOKENS = TEMPLATE_TOKENS / 2;

    public GenerationRoute {
        if (model == null || model.isBlank() || strategy == null || outputTokens <= 0 || outputTokens >= contextTokens) {
            throw new IllegalArgumentException("A model, a prompt strategy and an output bound below the context are required");
        }
        if (maxTotal == null || !maxTotal.isPositive() || maxOutputLength <= 0) {
            throw new IllegalArgumentException("A total time and an output length above zero are required");
        }
        if (profile == null) {
            throw new IllegalArgumentException("A profile, or its absence, is required");
        }
    }

    /** A base model called directly runs the instruction of the application. */
    public static GenerationRoute base(String model, int contextTokens, int outputTokens, Duration maxTotal, int maxOutputLength) {
        return new GenerationRoute(model, PromptStrategy.INJECTED, contextTokens, outputTokens, maxTotal, maxOutputLength,
                Optional.empty());
    }

    /** A published profile brings its model, its strategy and the token bounds it was qualified with. */
    public static GenerationRoute of(ModelProfile profile, Duration maxTotal, int maxOutputLength) {
        return new GenerationRoute(profile.model(), profile.strategy(), profile.contextTokens(), profile.outputTokens(), maxTotal,
                maxOutputLength, Optional.of(profile));
    }

    /**
     * Same route with the total time its usage declares.
     *
     * @param ceiling longest total time the server accepts for a usage
     * @throws IllegalArgumentException for a time that is not above zero, or that exceeds the ceiling
     */
    public GenerationRoute withMaxTotal(Duration declared, Duration ceiling) {
        if (!declared.isPositive() || declared.compareTo(ceiling) > 0) {
            throw new IllegalArgumentException(declared + " is not above zero and at most " + ceiling);
        }
        return new GenerationRoute(model, strategy, contextTokens, outputTokens, declared, maxOutputLength, profile);
    }

    /**
     * Same route with the output length its usage declares.
     *
     * @param ceiling longest output the server accepts for a usage, in code points
     * @throws IllegalArgumentException for a length that is not above zero, or that exceeds the ceiling
     */
    public GenerationRoute withMaxOutputLength(int declared, int ceiling) {
        if (declared <= 0 || declared > ceiling) {
            throw new IllegalArgumentException(declared + " is not above zero and at most " + ceiling);
        }
        return new GenerationRoute(model, strategy, contextTokens, outputTokens, maxTotal, declared, profile);
    }

    /**
     * Refuses, before any admission, a request the route cannot serve.
     *
     * @throws GatewayFailure INVALID_INPUT for a blank text or instruction, for a text next to a conversation or neither
     *         of them, for a conversation that is empty, that the user does not end or that holds a blank message or a
     *         role other than the user and the assistant, for an instruction and turns above {@link InputText#MAX_LENGTH}
     *         code points together, and for an instruction that contradicts the strategy; CONTEXT_LIMIT when they may
     *         exceed the context
     */
    public void accept(GenerationRequest request) {
        String instruction = request.instruction();
        if (!wellFormed(request) || instruction != null && !InputText.accepts(instruction)
                || codePoints(instruction) + codePoints(request.turns()) > InputText.MAX_LENGTH) {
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
        List<ChatMessage> turns = request.turns();
        long upperBound = (long) utf8Length(request.instruction()) + utf8Length(turns) + runtimeInstructionBytes
                + TEMPLATE_TOKENS + (long) TURN_TOKENS * (turns.size() - 1) + outputTokens;
        if (upperBound > contextTokens) {
            throw new GatewayFailure(GatewayFailure.Code.CONTEXT_LIMIT);
        }
    }

    /**
     * Messages of one request, turns in their order. The instruction of the application is the only system message, and
     * travels only when the runtime carries none.
     */
    public List<ChatMessage> messages(GenerationRequest request) {
        List<ChatMessage> turns = request.turns();
        if (strategy == PromptStrategy.EMBEDDED) {
            return turns;
        }
        List<ChatMessage> messages = new ArrayList<>(turns.size() + 1);
        messages.add(new ChatMessage(ChatMessage.SYSTEM, request.instruction()));
        messages.addAll(turns);
        return List.copyOf(messages);
    }

    /** A profile with its own instruction runs with the generation parameters it was qualified with. */
    public boolean sendsOptions() {
        return strategy == PromptStrategy.INJECTED;
    }

    /** An EMBEDDED runtime carries its instruction; an INJECTED one carries none. */
    public boolean acceptsRuntime(boolean carriesInstruction) {
        return carriesInstruction == (strategy == PromptStrategy.EMBEDDED);
    }

    /** One text, or a conversation of the user and the assistant that the user ends: never both, and no blank content. */
    private static boolean wellFormed(GenerationRequest request) {
        List<ChatMessage> messages = request.messages();
        if (messages == null) {
            return InputText.accepts(request.text());
        }
        return request.text() == null && !messages.isEmpty() && messages.stream().allMatch(GenerationRoute::isTurn)
                && ChatMessage.USER.equals(messages.getLast().role());
    }

    private static boolean isTurn(ChatMessage message) {
        return (ChatMessage.USER.equals(message.role()) || ChatMessage.ASSISTANT.equals(message.role()))
                && InputText.accepts(message.content());
    }

    private static int codePoints(List<ChatMessage> turns) {
        return turns.stream().mapToInt(turn -> codePoints(turn.content())).sum();
    }

    private static int codePoints(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }

    private static long utf8Length(List<ChatMessage> turns) {
        return turns.stream().mapToLong(turn -> utf8Length(turn.content())).sum();
    }

    private static int utf8Length(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }
}
