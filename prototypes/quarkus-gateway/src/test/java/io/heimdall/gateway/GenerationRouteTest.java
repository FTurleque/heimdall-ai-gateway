package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InputBound.Room;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What a route accepts and what it sends (GNR-01, GNR-05, GNR-06), and which usages an application may name (GNR-04). */
class GenerationRouteTest {

    private static final String INSTRUCTION = "Consigne synthétique.";
    private static final Duration CEILING = Duration.ofSeconds(90);
    private static final GenerationRoute INJECTED = TestRoutes.base("local:7b", 16_384, 400);
    private static final GenerationRoute EMBEDDED = TestRoutes.embedded("essai-embedded:0.1.0", 16_384, 256);

    @Test
    void GNR_01_S1_acceptsAnInstructionAndATextOnAnInjectedRoute() {
        assertDoesNotThrow(() -> INJECTED.accept(request(INSTRUCTION, "Texte synthétique.")));
    }

    @Test
    void GNR_01_S2_acceptsTwelveThousandCodePointsTogether() {
        String emoji = Character.toString(0x1F600);
        GenerationRoute wide = TestRoutes.base("local:7b", 100_000, 400);
        assertDoesNotThrow(() -> wide.accept(request(emoji.repeat(4_000), emoji.repeat(8_000))));
        assertDoesNotThrow(() -> wide.accept(request("a", "b".repeat(11_999))));
    }

    @Test
    void GNR_01_S3_refusesOneCodePointMoreAndABlankText() {
        String emoji = Character.toString(0x1F600);
        GenerationRoute wide = TestRoutes.base("local:7b", 100_000, 400);
        assertEquals(Code.INVALID_INPUT, refusal(wide, request(emoji.repeat(4_000), emoji.repeat(8_001))));
        assertEquals(Code.INVALID_INPUT, refusal(wide, request("a", "b".repeat(12_000))));
        assertEquals(Code.INVALID_INPUT, refusal(wide, request("a".repeat(12_001), "b")));
        for (String blank : new String[] {null, "", " \n", "\u00A0\uFEFF"}) {
            assertEquals(Code.INVALID_INPUT, refusal(wide, request(INSTRUCTION, blank)));
        }
    }

    @Test
    void refusesABlankInstruction() {
        for (String blank : new String[] {"", " ", "\u00A0"}) {
            assertEquals(Code.INVALID_INPUT, refusal(INJECTED, request(blank, "Texte.")));
            assertEquals(Code.INVALID_INPUT, refusal(EMBEDDED, request(blank, "Texte.")));
        }
    }

    @Test
    void GNR_05_S2_refusesAnInjectedRouteWithoutInstruction() {
        assertEquals(Code.INVALID_INPUT, refusal(INJECTED, request(null, "Texte.")));
    }

    @Test
    void GNR_05_S3_refusesAnInstructionOnAnEmbeddedRoute() {
        assertEquals(Code.INVALID_INPUT, refusal(EMBEDDED, request(INSTRUCTION, "Texte.")));
        assertDoesNotThrow(() -> EMBEDDED.accept(request(null, "Texte.")));
    }

    @Test
    void GNR_06_S1_refusesWhatMayExceedTheContextCountedInBytes() {
        // 1,000 tokens of context, 100 of output and 64 of template leave 836 bytes.
        GenerationRoute narrow = TestRoutes.base("local:7b", 1_000, 100);
        assertDoesNotThrow(() -> narrow.accept(request("a".repeat(36), "b".repeat(800))));
        assertEquals(Code.CONTEXT_LIMIT, refusal(narrow, request("a".repeat(37), "b".repeat(800))));
        assertEquals(Code.CONTEXT_LIMIT, refusal(narrow, request("a".repeat(36), "é".repeat(401))));
        assertDoesNotThrow(() -> narrow.accept(request("a".repeat(36), "é".repeat(400))));
    }

    @Test
    void countsTheInstructionOfTheRuntimeInTheContext() {
        GenerationRoute narrow = TestRoutes.embedded("essai-embedded:0.1.0", 1_000, 100);
        GenerationRequest request = request(null, "b".repeat(800));
        assertEquals(Room.FITS, narrow.room(request, 36, OptionalInt.empty()));
        assertEquals(Room.NEEDS_COUNT, narrow.room(request, 37, OptionalInt.empty()));
        assertEquals(Room.FITS, narrow.room(request, 5_000, OptionalInt.of(36)));
        assertEquals(Room.EXCEEDS, narrow.room(request, 5_000, OptionalInt.of(37)));
    }

    @Test
    void anInvalidLengthIsRefusedBeforeTheContext() {
        GenerationRoute narrow = TestRoutes.base("local:7b", 1_000, 100);
        assertEquals(Code.INVALID_INPUT, refusal(narrow, request("a", "b".repeat(12_000))));
        assertEquals(Code.INVALID_INPUT, refusal(narrow, request(null, "b".repeat(2_000))));
    }

    @Test
    void GNR_05_sendsOneInstructionOnAnInjectedRouteAndNoneOnAnEmbeddedOne() {
        assertEquals(List.of(new ChatMessage(ChatMessage.SYSTEM, INSTRUCTION), new ChatMessage(ChatMessage.USER, "Texte.")),
                INJECTED.messages(request(INSTRUCTION, "Texte.")));
        assertEquals(List.of(new ChatMessage(ChatMessage.USER, "Texte.")), EMBEDDED.messages(request(null, "Texte.")));
        assertTrue(INJECTED.sendsOptions());
        assertFalse(EMBEDDED.sendsOptions());
    }

    @Test
    void acceptsTheRuntimeItsStrategyDescribes() {
        assertTrue(INJECTED.acceptsRuntime(false));
        assertFalse(INJECTED.acceptsRuntime(true));
        assertTrue(EMBEDDED.acceptsRuntime(true));
        assertFalse(EMBEDDED.acceptsRuntime(false));
    }

    @Test
    void takesItsModelStrategyAndBoundsFromAProfile() {
        ModelProfile profile = TestProfiles.embedded("essai", "essai:0.1.0", 4_096, 256);
        GenerationRoute route = GenerationRoute.of(profile, TestRoutes.MAX_TOTAL, 4_000);
        assertEquals(new GenerationRoute("essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, TestRoutes.MAX_TOTAL, 4_000, Optional.of(profile)), route);
        assertEquals(Optional.of(profile), route.withMaxTotal(CEILING, CEILING).withMaxOutputLength(9_000, 9_000).profile(), "the bounds of a usage keep its profile");
        assertEquals(Optional.empty(), GenerationRoute.base("local:7b", 8_192, 400, CEILING, 4_000).profile());
        assertEquals(PromptStrategy.INJECTED, INJECTED.strategy());
    }

    @Test
    void refusesAnIncompleteRoute() {
        assertThrows(IllegalArgumentException.class, () -> TestRoutes.base(null, 8_192, 400));
        assertThrows(IllegalArgumentException.class, () -> TestRoutes.base(" ", 8_192, 400));
        assertThrows(IllegalArgumentException.class, () -> TestRoutes.route("local:7b", null, 8_192, 400));
        assertThrows(IllegalArgumentException.class, () -> TestRoutes.base("local:7b", 8_192, 0));
        assertThrows(IllegalArgumentException.class, () -> TestRoutes.base("local:7b", 400, 400));
        assertThrows(IllegalArgumentException.class,
                () -> new GenerationRoute("local:7b", PromptStrategy.INJECTED, 8_192, 400, CEILING, 4_000, null));
        assertDoesNotThrow(() -> TestRoutes.base("local:7b", 401, 400));
        assertDoesNotThrow(() -> TestRoutes.base("local:7b", 8_192, 1));
    }

    @Test
    void refusesARouteWithoutATotalTimeOrAnOutputLength() {
        for (Duration total : new Duration[] {null, Duration.ZERO, Duration.ofNanos(-1)}) {
            assertThrows(IllegalArgumentException.class, () -> GenerationRoute.base("local:7b", 8_192, 400, total, 4_000));
        }
        for (int length : new int[] {0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> GenerationRoute.base("local:7b", 8_192, 400, CEILING, length));
        }
        assertDoesNotThrow(() -> GenerationRoute.base("local:7b", 8_192, 400, Duration.ofNanos(1), 1));
    }

    @Test
    void BRN_03_S1_takesABoundAtItsCeilingAndKeepsTheRest() {
        assertEquals(new GenerationRoute("local:7b", PromptStrategy.INJECTED, 16_384, 400, CEILING, 4_000, Optional.empty()), INJECTED.withMaxTotal(CEILING, CEILING));
        assertEquals(new GenerationRoute("local:7b", PromptStrategy.INJECTED, 16_384, 400, INJECTED.maxTotal(), 9_000, Optional.empty()),
                INJECTED.withMaxOutputLength(9_000, 9_000));
        assertEquals(1, INJECTED.withMaxOutputLength(1, 9_000).maxOutputLength());
        assertEquals(Duration.ofNanos(1), INJECTED.withMaxTotal(Duration.ofNanos(1), CEILING).maxTotal());
    }

    @Test
    void BRN_03_S2_refusesABoundAboveItsCeiling() {
        assertThrows(IllegalArgumentException.class, () -> INJECTED.withMaxTotal(CEILING.plusSeconds(1), CEILING));
        assertThrows(IllegalArgumentException.class, () -> INJECTED.withMaxOutputLength(9_001, 9_000));
    }

    @Test
    void BRN_03_S3_refusesABoundThatIsNotAboveZero() {
        for (int value : new int[] {0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> INJECTED.withMaxTotal(Duration.ofSeconds(value), CEILING));
            IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> INJECTED.withMaxOutputLength(value, 9_000));
            assertEquals(value + " is not above zero and at most 9000", refusal.getMessage());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "fiche-reglementaire", "profil-2", "0", "a-b-c"})
    void GNR_03_namesAUsageInLowerCaseDigitsAndSingleHyphens(String usage) {
        assertTrue(GenerationRoutes.names(usage));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Fiche", "fiche-", "-fiche", "a--b", "a b", "modele:7b", "a.b", "é", "a_b"})
    void GNR_03_S4_refusesAnyOtherForm(String usage) {
        assertFalse(GenerationRoutes.names(usage));
    }

    @Test
    void GNR_03_S4_boundsTheLengthOfAUsage() {
        assertFalse(GenerationRoutes.names(null));
        assertTrue(GenerationRoutes.names("a".repeat(GenerationRoutes.MAX_USAGE_LENGTH)));
        assertFalse(GenerationRoutes.names("a".repeat(GenerationRoutes.MAX_USAGE_LENGTH + 1)));
    }

    @Test
    void GNR_03_S2_S3_givesEachApplicationAndEachUsageItsOwnRoute() {
        GenerationRoute other = TestRoutes.base("autre:1b", 4_096, 128);
        GenerationRoutes routes = new GenerationRoutes(Map.of("argos", Map.of("fiche", INJECTED, "analyse", other),
                "jarvis", Map.of("fiche", EMBEDDED)));
        assertEquals(INJECTED, routes.route(client("argos"), "fiche"));
        assertEquals(other, routes.route(client("argos"), "analyse"));
        assertEquals(EMBEDDED, routes.route(client("jarvis"), "fiche"));
    }

    @Test
    void GNR_04_S2_refusesAlikeAUsageOfAnotherApplicationAndAnUnknownOne() {
        GenerationRoutes routes = new GenerationRoutes(Map.of("argos", Map.of("fiche", INJECTED), "jarvis", Map.of("approfondir", EMBEDDED)));
        for (String usage : new String[] {"approfondir", "inconnu", null}) {
            assertFalse(routes.declares(client("argos"), usage));
            assertEquals(Code.FORBIDDEN, assertThrows(GatewayFailure.class, () -> routes.route(client("argos"), usage)).code());
        }
        assertTrue(routes.declares(client("argos"), "fiche"));
        assertFalse(routes.declares(client("minos"), "fiche"));
        assertEquals(Code.FORBIDDEN, assertThrows(GatewayFailure.class, () -> routes.route(client("minos"), "fiche")).code());
        assertFalse(new GenerationRoutes(Map.of()).declares(client("argos"), "fiche"));
    }

    @Test
    void refusesADeclaredUsageOutsideTheFormOfTheContract() {
        Map<String, Map<String, GenerationRoute>> declared = Map.of("argos", Map.of("Fiche", INJECTED));
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> new GenerationRoutes(declared));
        assertTrue(refusal.getMessage().contains("argos"), refusal.getMessage());
    }

    private static Client client(String alias) {
        return TestClients.client(alias, TestClients.COMMON, "generation");
    }

    private static GenerationRequest request(String instruction, String text) {
        return new GenerationRequest("fiche", instruction, text, null);
    }

    private static Code refusal(GenerationRoute route, GenerationRequest request) {
        return assertThrows(GatewayFailure.class, () -> route.accept(request)).code();
    }
}
