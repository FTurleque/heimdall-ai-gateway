package io.heimdall.client;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Objects;

/**
 * Generation for a usage that the operator declared for the application. It names neither model nor setting, and the
 * gateway alone checks its bounds.
 */
public final class GenerationRequest {

    private final String usage;
    private final String instruction;
    private final String text;
    private final List<ConversationMessage> messages;

    private GenerationRequest(String usage, String instruction, String text, List<ConversationMessage> messages) {
        this.usage = Objects.requireNonNull(usage, "usage");
        this.instruction = instruction;
        this.text = text;
        this.messages = messages;
    }

    /** Request on one text. */
    public static GenerationRequest ofText(String usage, String text) {
        return new GenerationRequest(usage, null, Objects.requireNonNull(text, "text"), List.of());
    }

    /** Request on a whole conversation, in the order of its turns: the gateway keeps none of them. */
    public static GenerationRequest ofConversation(String usage, List<ConversationMessage> messages) {
        return new GenerationRequest(usage, null, null, List.copyOf(messages));
    }

    /** Same request with the instruction of the application, required when the usage leads to a base model. */
    public GenerationRequest withInstruction(String instruction) {
        return new GenerationRequest(usage, Objects.requireNonNull(instruction, "instruction"), text, messages);
    }

    String usage() {
        return usage;
    }

    ObjectNode body() {
        ObjectNode body = JsonNodeFactory.instance.objectNode().put("usage", usage);
        if (instruction != null) {
            body.put("instruction", instruction);
        }
        if (text != null) {
            return body.put("text", text);
        }
        ArrayNode turns = body.putArray("messages");
        messages.forEach(message -> turns.addObject().put("role", message.role().label()).put("content", message.content()));
        return body;
    }

    /** Leaves the instruction, the text and the messages out. */
    @Override
    public String toString() {
        return "GenerationRequest[usage=" + usage + "]";
    }
}
