package io.heimdall.client;

import java.util.Objects;

/** One turn of a conversation. The instruction of the application is not a turn: it goes in the request. */
public record ConversationMessage(Role role, String content) {

    /** Who speaks. The contract has no other role. */
    public enum Role {
        USER("user"), ASSISTANT("assistant");

        private final String label;

        Role(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }
    }

    public ConversationMessage {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(content, "content");
    }

    public static ConversationMessage user(String content) {
        return new ConversationMessage(Role.USER, content);
    }

    public static ConversationMessage assistant(String content) {
        return new ConversationMessage(Role.ASSISTANT, content);
    }

    /** Leaves the content out. */
    @Override
    public String toString() {
        return "ConversationMessage[role=" + role + "]";
    }
}
