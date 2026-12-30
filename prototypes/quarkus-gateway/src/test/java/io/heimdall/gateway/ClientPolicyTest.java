package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.Recognised;
import io.heimdall.gateway.domain.TokenRank;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClientPolicyTest {

    private static final Client ARGOS = TestClients.client("argos", TestClients.COMMON, "summary");
    private static final Client MORPHEUS = TestClients.client("morpheus", TestClients.COMMON);
    private static final Client JARVIS = TestClients.client("jarvis", TestClients.COMMON, "summary");

    private final ClientPolicy policy = new ClientPolicy(List.of(current(ARGOS, token("a")), next(ARGOS, token("a2")),
            current(MORPHEUS, token("m")), current(JARVIS, token("j"))));

    @Test
    void JET_01_S1_recognisesTheSameClientByEitherToken() {
        assertEquals(new Recognised(ARGOS, TokenRank.CURRENT), policy.authorize(token("a"), "summary"));
        assertEquals(new Recognised(ARGOS, TokenRank.NEXT), policy.authorize(token("a2"), "summary"));
        assertSame(policy.authorize(token("a"), "summary").client(), policy.authorize(token("a2"), "summary").client());
    }

    @Test
    void JET_01_S3_recognisesAClientWithoutNextToken() {
        assertEquals(new Recognised(JARVIS, TokenRank.CURRENT), policy.authorize(token("j"), "summary"));
    }

    @Test
    void JET_02_refusesATokenThePolicyNoLongerDeclares() {
        ClientPolicy replaced = new ClientPolicy(List.of(current(ARGOS, token("a2"))));
        assertEquals(Code.UNAUTHENTICATED, refusal(replaced, token("a")).code());
        assertEquals(new Recognised(ARGOS, TokenRank.CURRENT), replaced.authorize(token("a2"), "summary"));
        ClientPolicy abandoned = new ClientPolicy(List.of(current(ARGOS, token("a"))));
        assertEquals(Code.UNAUTHENTICATED, refusal(abandoned, token("a2")).code());
    }

    @Test
    void refusesUnknownMissingAndUngranted() {
        for (String token : new String[] {null, " ", token("x")}) {
            GatewayFailure unknown = refusal(policy, token);
            assertEquals(Code.UNAUTHENTICATED, unknown.code());
            assertEquals(Optional.empty(), unknown.recognised());
        }
        GatewayFailure ungranted = refusal(policy, token("m"));
        assertEquals(Code.FORBIDDEN, ungranted.code());
        assertEquals(Optional.of(new Recognised(MORPHEUS, TokenRank.CURRENT)), ungranted.recognised());
    }

    @Test
    void emptyPolicyRefusesEverybody() {
        assertEquals(Code.UNAUTHENTICATED, refusal(new ClientPolicy(List.of()), token("a")).code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void JET_03_refusesABlankTokenAndNamesItsKey(String blank) {
        List<DeclaredToken> tokens = List.of(current(ARGOS, token("a")), next(ARGOS, blank));
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(tokens));
        assertTrue(refusal.getMessage().contains("argos.next"), refusal.getMessage());
    }

    @Test
    void JET_03_S1_refusesATokenSharedByTwoClients() {
        assertDuplicate(next(ARGOS, token("SENTINELLE")), current(JARVIS, token("SENTINELLE")));
        assertDuplicate(current(ARGOS, token("SENTINELLE")), current(JARVIS, token("SENTINELLE")));
        assertDuplicate(next(ARGOS, token("SENTINELLE")), next(JARVIS, token("SENTINELLE")));
    }

    @Test
    void JET_03_S2_refusesATokenRepeatedForOneClient() {
        assertDuplicate(current(ARGOS, token("SENTINELLE")), next(ARGOS, token("SENTINELLE")));
    }

    @Test
    void JET_03_S3_acceptsDistinctTokens() {
        assertDoesNotThrow(() -> new ClientPolicy(List.of(current(ARGOS, token("a")), next(ARGOS, token("a2")),
                current(MORPHEUS, token("m")), next(MORPHEUS, token("m2")), current(JARVIS, token("j")), next(JARVIS, token("j2")))));
    }

    @Test
    void JET_05_S1_S3_refusesATokenOneCharacterShortAndNamesItsKeyAndTheLengthOnly() {
        String tooShort = "SENTINELLE-SENTINELLE-SENTINELL";
        assertEquals(31, tooShort.length());
        for (DeclaredToken declared : List.of(current(ARGOS, tooShort), next(ARGOS, tooShort))) {
            List<DeclaredToken> tokens = List.of(current(JARVIS, token("j")), declared);
            String message = assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(tokens)).getMessage();
            assertEquals(declared.key() + " holds less than 32 characters", message);
        }
    }

    /** The neighbours of each bound, then what a copy adds without showing it, wherever it stands in a token long enough. */
    @ParameterizedTest
    @ValueSource(ints = {0x00, 0x09, 0x0A, 0x20, 0x7F, 0xA0, 0xE9, 0x200B, 0xFEFF, 0x1F600})
    void JET_06_S1_S2_S4_refusesACharacterOutsideVisibleAsciiAndNamesTheKeyOnly(int character) {
        String refused = Character.toString(character);
        for (String value : List.of(refused + token("SENTINELLE"), token("SENTINELLE") + refused, token("SENTINELLE") + refused + "fin")) {
            for (DeclaredToken declared : List.of(current(ARGOS, value), next(ARGOS, value))) {
                assertEquals(declared.key() + " holds a character that is not visible ASCII", startRefusal(current(JARVIS, token("j")), declared));
            }
        }
    }

    @Test
    void JET_06_S3_acceptsEveryVisibleAsciiCharacter() {
        StringBuilder every = new StringBuilder();
        for (char character = 0x21; character <= 0x7E; character++) {
            every.append(character);
        }
        assertEquals(94, every.length());
        for (String value : List.of(every.toString(), "!".repeat(32), "~".repeat(32))) {
            ClientPolicy accepting = new ClientPolicy(List.of(current(ARGOS, token("a")), next(ARGOS, value)));
            assertEquals(new Recognised(ARGOS, TokenRank.NEXT), accepting.authorize(value, "summary"));
        }
    }

    /** The characters come before the length, which then counts one unit for each of them. */
    @ParameterizedTest
    @ValueSource(ints = {1, 16, 32})
    void JET_06_S1_namesTheCharactersOfATokenWhateverItsLength(int count) {
        assertEquals("argos.current holds a character that is not visible ASCII",
                startRefusal(current(ARGOS, Character.toString(0x1F600).repeat(count))));
    }

    @Test
    void JET_05_S2_acceptsATokenOfTheLeastLength() {
        String least = "SENTINELLE-SENTINELLE-SENTINELLE";
        assertEquals(ClientPolicy.MIN_TOKEN_LENGTH, least.length());
        ClientPolicy shortest = new ClientPolicy(List.of(current(ARGOS, least)));
        assertEquals(new Recognised(ARGOS, TokenRank.CURRENT), shortest.authorize(least, "summary"));
    }

    /** An operation declared in the code and missing from the set would be refused at start-up. */
    @Test
    void CFG_02_offersEveryOperationTheCodeDeclares() throws IllegalAccessException {
        Set<String> declared = new HashSet<>();
        for (Field field : Operations.class.getFields()) {
            if (field.getType() == String.class) {
                declared.add((String) field.get(null));
            }
        }
        assertEquals(declared, Operations.OFFERED);
        assertEquals(4, declared.size());
    }

    @Test
    void aDeclaredTokenNeverPrintsItsValue() {
        String printed = next(ARGOS, token("SENTINELLE")).toString();
        assertTrue(printed.contains("argos.next"), printed);
        assertFalse(printed.contains("SENTINELLE"), printed);
    }

    private static String startRefusal(DeclaredToken... tokens) {
        return assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(List.of(tokens))).getMessage();
    }

    private static void assertDuplicate(DeclaredToken one, DeclaredToken other) {
        // Another token stands between them: the comparison covers every pair, not neighbours only.
        List<DeclaredToken> tokens = List.of(one, current(MORPHEUS, token("m")), other);
        String message = assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(tokens)).getMessage();
        assertTrue(message.contains(one.key()) && message.contains(other.key()), message);
        assertFalse(message.contains("SENTINELLE"), message);
    }

    /** Fictitious token of an accepted length, distinct for each mark. */
    private static String token(String mark) {
        return ("jeton-fictif-" + mark + "-").repeat(3);
    }

    private static DeclaredToken current(Client client, String value) {
        return new DeclaredToken(client.alias() + ".current", value, client, TokenRank.CURRENT);
    }

    private static DeclaredToken next(Client client, String value) {
        return new DeclaredToken(client.alias() + ".next", value, client, TokenRank.NEXT);
    }

    private static GatewayFailure refusal(ClientPolicy policy, String token) {
        return assertThrows(GatewayFailure.class, () -> policy.authorize(token, "summary"));
    }
}
