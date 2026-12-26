package io.heimdall.gateway.domain;

import java.util.OptionalInt;

/**
 * Upper bound of what a request takes in the context of a model. A token covers at least one UTF-8 byte: a byte count is
 * a proven bound of a token count.
 *
 * @param contextTokens context size of the runtime
 * @param outputTokens tokens reserved for the answer
 */
public record InputBound(int contextTokens, int outputTokens) {

    /** Whether a request fits the context. */
    public enum Room {
        FITS,
        /** It may exceed the context, whatever the engine counts for the instruction of the runtime. */
        EXCEEDS,
        /** Only the instruction of the runtime, counted in bytes, makes it exceed the context: its token count settles it (PRS-09). */
        NEEDS_COUNT
    }

    /** Margin for the chat template around an instruction and one turn. */
    static final int TEMPLATE_TOKENS = 64;

    /** Margin for the chat template around each further turn of a conversation. */
    static final int TURN_TOKENS = TEMPLATE_TOKENS / 2;

    /**
     * @param sentBytes UTF-8 length of every text the request carries, an instruction sent with it included
     * @param turns turns of the conversation, 1 for a single text
     * @param carriedBytes UTF-8 length of the instruction the runtime carries, 0 when it carries none
     * @param carriedTokens tokens the engine counts for that instruction, empty when it was not asked
     */
    public Room decide(long sentBytes, int turns, int carriedBytes, OptionalInt carriedTokens) {
        long withoutInstruction = sentBytes + TEMPLATE_TOKENS + (long) TURN_TOKENS * (turns - 1) + outputTokens;
        if (withoutInstruction + carriedTokens.orElse(carriedBytes) <= contextTokens) {
            return Room.FITS;
        }
        return carriedTokens.isPresent() || withoutInstruction > contextTokens ? Room.EXCEEDS : Room.NEEDS_COUNT;
    }
}
