package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.PromptStrategy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What a route accepts of a conversation and what it sends of it (DLG-01, DLG-02). Messages are synthetic. */
class ConversationTest {

    private static final String INSTRUCTION = "Consigne synthétique.";
    private static final GenerationRoute INJECTED = GenerationRoute.base("local:7b", 16_384, 400);
    private static final GenerationRoute EMBEDDED = new GenerationRoute("essai-embedded:0.1.0", PromptStrategy.EMBEDDED, 16_384, 256);
    private static final GenerationRoute WIDE = GenerationRoute.base("local:7b", 100_000, 400);

    @Test
    void DLG_01_S1_acceptsTurnsOfTheUserAndOfTheAssistantThatAUserTurnEnds() {
        assertDoesNotThrow(() -> INJECTED.accept(conversation(INSTRUCTION, user("Un"), assistant("Deux"), user("Trois"))));
        assertDoesNotThrow(() -> INJECTED.accept(conversation(INSTRUCTION, user("Un"))));
        assertDoesNotThrow(() -> INJECTED.accept(conversation(INSTRUCTION, user("Un"), user("Deux"))));
        assertDoesNotThrow(() -> EMBEDDED.accept(conversation(null, user("Un"), assistant("Deux"), user("Trois"))));
    }

    @Test
    void DLG_01_S2_S3_countsTheInstructionAndEveryMessageInTheBound() {
        String emoji = Character.toString(0x1F600);
        assertDoesNotThrow(() -> WIDE.accept(conversation(emoji.repeat(2_000), user(emoji.repeat(4_000)), assistant("a".repeat(3_000)),
                user("b".repeat(3_000)))));
        assertEquals(Code.INVALID_INPUT, refusal(WIDE, conversation(emoji.repeat(2_000), user(emoji.repeat(4_000)),
                assistant("a".repeat(3_000)), user("b".repeat(3_001)))));
        assertEquals(Code.INVALID_INPUT, refusal(WIDE, conversation("a", user("b".repeat(6_000)), user("c".repeat(6_000)))));
        assertDoesNotThrow(() -> WIDE.accept(conversation("a", user("b".repeat(6_000)), user("c".repeat(5_999)))));
    }

    @Test
    void DLG_01_S4_refusesAnEmptyConversationAndOneTheAssistantEnds() {
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION)));
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION, user("Un"), assistant("Deux"))));
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION, assistant("Deux"))));
    }

    @Test
    void DLG_01_S4_refusesABlankMessage() {
        for (String blank : new String[] {"", " \n", "\u00A0\uFEFF"}) {
            assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION, user(blank))));
            assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION, user("Un"), assistant(blank), user("Trois"))));
        }
    }

    @Test
    void DLG_01_S4_refusesATextNextToAConversationAndARequestWithNeither() {
        List<ChatMessage> turns = List.of(user("Un"));
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, new GenerationRequest("fiche", INSTRUCTION, "Texte.", turns, null)));
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, new GenerationRequest("fiche", INSTRUCTION, " ", turns, null)));
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, new GenerationRequest("fiche", INSTRUCTION, null, null, null)));
    }

    @Test
    void DLG_02_S1_refusesAnyRoleButTheUserAndTheAssistant() {
        for (String role : new String[] {"system", "tool", "developer", "User", ""}) {
            assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION, new ChatMessage(role, "Un"), user("Deux"))), role);
            assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(INSTRUCTION, new ChatMessage(role, "Un"))), role);
        }
    }

    @Test
    void DLG_02_S2_sendsTheInstructionAsTheOnlySystemMessageThenTheTurnsInOrder() {
        List<ChatMessage> turns = List.of(user("Un"), assistant("Deux"), user("Trois"));
        List<ChatMessage> expected = new ArrayList<>(List.of(new ChatMessage(ChatMessage.SYSTEM, INSTRUCTION)));
        expected.addAll(turns);
        assertEquals(expected, INJECTED.messages(new GenerationRequest("fiche", INSTRUCTION, null, turns, null)));
        assertEquals(turns, EMBEDDED.messages(new GenerationRequest("fiche", null, null, turns, null)));
    }

    @Test
    void refusesAConversationThatContradictsTheStrategyOfTheRoute() {
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, conversation(null, user("Un"))));
        assertEquals(Code.INVALID_INPUT, refusal(EMBEDDED, conversation(INSTRUCTION, user("Un"))));
    }

    @Test
    void countsEveryMessageAndItsShareOfTheTemplateInTheContext() {
        // 1,000 tokens of context, 100 of output and 64 of template leave 836 bytes to an instruction and one turn;
        // each further turn takes 32 more for the template.
        GenerationRoute narrow = GenerationRoute.base("local:7b", 1_000, 100);
        assertDoesNotThrow(() -> narrow.accept(conversation("a".repeat(36), user("b".repeat(800)))));
        assertEquals(Code.CONTEXT_LIMIT, refusal(narrow, conversation("a".repeat(37), user("b".repeat(800)))));
        assertDoesNotThrow(() -> narrow.accept(conversation("a".repeat(36), user("b".repeat(300)), assistant("é".repeat(100)),
                user("c".repeat(236)))));
        assertEquals(Code.CONTEXT_LIMIT, refusal(narrow, conversation("a".repeat(36), user("b".repeat(300)), assistant("é".repeat(100)),
                user("c".repeat(237)))));
        GenerationRequest request = conversation("a".repeat(36), user("b".repeat(300)), assistant("é".repeat(100)), user("c".repeat(200)));
        assertDoesNotThrow(() -> narrow.requireRoom(request, 36));
        assertEquals(Code.CONTEXT_LIMIT, assertThrows(GatewayFailure.class, () -> narrow.requireRoom(request, 37)).code());
    }

    @Test
    void keepsItsOwnCopyOfTheTurnsAndGivesATextAsOneTurn() {
        List<ChatMessage> turns = new ArrayList<>(List.of(user("Un")));
        GenerationRequest request = new GenerationRequest("fiche", INSTRUCTION, null, turns, null);
        turns.add(assistant("Deux"));
        assertEquals(List.of(user("Un")), request.turns());
        GenerationRequest text = new GenerationRequest("fiche", INSTRUCTION, "Texte.", null);
        assertNull(text.messages());
        assertEquals(List.of(user("Texte.")), text.turns());
    }

    private static ChatMessage user(String content) {
        return new ChatMessage(ChatMessage.USER, content);
    }

    private static ChatMessage assistant(String content) {
        return new ChatMessage(ChatMessage.ASSISTANT, content);
    }

    private static GenerationRequest conversation(String instruction, ChatMessage... turns) {
        return new GenerationRequest("fiche", instruction, null, List.of(turns), null);
    }

    private static Code refusal(GenerationRoute route, GenerationRequest request) {
        return assertThrows(GatewayFailure.class, () -> route.accept(request)).code();
    }
}
