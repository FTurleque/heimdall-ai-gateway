package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClientPolicyTest {

    private final ClientPolicy policy = new ClientPolicy(Map.of("token-a", TestClients.client("argos", TestClients.COMMON, "summary"),
            "token-m", TestClients.client("morpheus", TestClients.COMMON)));

    @Test
    void identifiesTheClientFromItsTokenOnly() {
        assertEquals("argos", policy.authorize("token-a", "summary").alias());
    }

    @Test
    void refusesUnknownMissingAndUngranted() {
        assertEquals(Code.UNAUTHENTICATED, refusal(policy, null));
        assertEquals(Code.UNAUTHENTICATED, refusal(policy, " "));
        assertEquals(Code.UNAUTHENTICATED, refusal(policy, "token-x"));
        assertEquals(Code.FORBIDDEN, refusal(policy, "token-m"));
    }

    @Test
    void emptyPolicyRefusesEverybody() {
        assertEquals(Code.UNAUTHENTICATED, refusal(new ClientPolicy(Map.of()), "token-a"));
    }

    @Test
    void blankConfiguredTokenIsRejected() {
        Map<String, Client> clients = Map.of("", TestClients.client("argos", TestClients.COMMON, "summary"));
        assertThrows(IllegalArgumentException.class, () -> new ClientPolicy(clients));
    }

    private static Code refusal(ClientPolicy policy, String token) {
        return assertThrows(GatewayFailure.class, () -> policy.authorize(token, "summary")).code();
    }
}
