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
import io.heimdall.gateway.domain.Recognised;
import io.heimdall.gateway.domain.TokenRank;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClientPolicyTest {

    private static final Client ARGOS = TestClients.client("argos", TestClients.COMMON, "summary");
    private static final Client MORPHEUS = TestClients.client("morpheus", TestClients.COMMON);
    private static final Client JARVIS = TestClients.client("jarvis", TestClients.COMMON, "summary");

    private final ClientPolicy policy = new ClientPolicy(List.of(current(ARGOS, "token-a"), next(ARGOS, "token-a2"),
            current(MORPHEUS, "token-m"), current(JARVIS, "token-j")));

    @Test
    void JET_01_S1_recognisesTheSameClientByEitherToken() {
        assertEquals(new Recognised(ARGOS, TokenRank.CURRENT), policy.authorize("token-a", "summary"));
        assertEquals(new Recognised(ARGOS, TokenRank.NEXT), policy.authorize("token-a2", "summary"));
        assertSame(policy.authorize("token-a", "summary").client(), policy.authorize("token-a2", "summary").client());
    }

    @Test
    void JET_01_S3_recognisesAClientWithoutNextToken() {
        assertEquals(new Recognised(JARVIS, TokenRank.CURRENT), policy.authorize("token-j", "summary"));
    }

    @Test
    void JET_02_refusesATokenThePolicyNoLongerDeclares() {
        ClientPolicy replaced = new ClientPolicy(List.of(current(ARGOS, "token-a2")));
        assertEquals(Code.UNAUTHENTICATED, refusal(replaced, "token-a").code());
        assertEquals(new Recognised(ARGOS, TokenRank.CURRENT), replaced.authorize("token-a2", "summary"));
        ClientPolicy abandoned = new ClientPolicy(List.of(current(ARGOS, "token-a")));
        assertEquals(Code.UNAUTHENTICATED, refusal(abandoned, "token-a2").code());
    }

    @Test
    void refusesUnknownMissingAndUngranted() {
        for (String token : new String[] {null, " ", "token-x"}) {
            GatewayFailure unknown = refusal(policy, token);
            assertEquals(Code.UNAUTHENTICATED, unknown.code());
            assertEquals(Optional.empty(), unknown.recognised());
        }
        GatewayFailure ungranted = refusal(policy, "token-m");
        assertEquals(Code.FORBIDDEN, ungranted.code());
        assertEquals(Optional.of(new Recognised(MORPHEUS, TokenRank.CURRENT)), ungranted.recognised());
    }

    @Test
    void emptyPolicyRefusesEverybody() {
        assertEquals(Code.UNAUTHENTICATED, refusal(new ClientPolicy(List.of()), "token-a").code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void JET_03_refusesABlankTokenAndNamesItsKey(String blank) {
        List<DeclaredToken> tokens = List.of(current(ARGOS, "token-a"), next(ARGOS, blank));
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(tokens));
        assertTrue(refusal.getMessage().contains("argos.next"), refusal.getMessage());
    }

    @Test
    void JET_03_S1_refusesATokenSharedByTwoClients() {
        assertDuplicate(next(ARGOS, "SENTINELLE-7"), current(JARVIS, "SENTINELLE-7"));
        assertDuplicate(current(ARGOS, "SENTINELLE-7"), current(JARVIS, "SENTINELLE-7"));
        assertDuplicate(next(ARGOS, "SENTINELLE-7"), next(JARVIS, "SENTINELLE-7"));
    }

    @Test
    void JET_03_S2_refusesATokenRepeatedForOneClient() {
        assertDuplicate(current(ARGOS, "SENTINELLE-7"), next(ARGOS, "SENTINELLE-7"));
    }

    @Test
    void JET_03_S3_acceptsDistinctTokens() {
        assertDoesNotThrow(() -> new ClientPolicy(List.of(current(ARGOS, "a"), next(ARGOS, "a2"), current(MORPHEUS, "m"),
                next(MORPHEUS, "m2"), current(JARVIS, "j"), next(JARVIS, "j2"))));
    }

    @Test
    void aDeclaredTokenNeverPrintsItsValue() {
        String printed = next(ARGOS, "SENTINELLE-7").toString();
        assertTrue(printed.contains("argos.next"), printed);
        assertFalse(printed.contains("SENTINELLE"), printed);
    }

    private static void assertDuplicate(DeclaredToken one, DeclaredToken other) {
        // Another token stands between them: the comparison covers every pair, not neighbours only.
        List<DeclaredToken> tokens = List.of(one, current(MORPHEUS, "token-m"), other);
        String message = assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(tokens)).getMessage();
        assertTrue(message.contains(one.key()) && message.contains(other.key()), message);
        assertFalse(message.contains("SENTINELLE"), message);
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
