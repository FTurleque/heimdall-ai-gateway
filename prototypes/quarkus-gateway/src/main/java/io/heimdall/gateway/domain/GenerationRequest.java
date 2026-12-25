package io.heimdall.gateway.domain;

import java.util.List;

/**
 * What an application asks the engine to produce for one of its usages: from one text, or from a conversation it sends
 * whole with each request.
 *
 * @param usage name the server policy declares for the application
 * @param instruction instruction of the application, or {@code null} when it sends none
 * @param text text the instruction applies to, or {@code null} when the request carries a conversation
 * @param messages turns of the conversation in their order, or {@code null} when the request carries a text
 * @param schema schema the answer must follow, or {@code null} for a plain text
 */
public record GenerationRequest(String usage, String instruction, String text, List<ChatMessage> messages, OutputSchema schema) {

    public GenerationRequest {
        messages = messages == null ? null : List.copyOf(messages);
    }

    /** Request that carries one text. */
    public GenerationRequest(String usage, String instruction, String text, OutputSchema schema) {
        this(usage, instruction, text, null, schema);
    }

    /** Turns the engine receives after the instruction: the conversation, or the text as its only turn. */
    public List<ChatMessage> turns() {
        return messages != null ? messages : List.of(new ChatMessage(ChatMessage.USER, text));
    }
}
