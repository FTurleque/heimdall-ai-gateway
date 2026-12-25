package io.heimdall.gateway;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.TokenRank;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/** Fictitious applications and their admission, for tests without a server. */
final class TestClients {

    /** Common values of the shipped configuration (ARCH-008). */
    static final ClientLimits COMMON = new ClientLimits(4, 600);

    private TestClients() {
    }

    static Client client(String alias, ClientLimits limits, String... operations) {
        return new Client(alias, Set.of(operations), limits);
    }

    /** Policy where each application has one token, its current one. */
    static ClientPolicy policy(Map<String, Client> clientsByToken) {
        return new ClientPolicy(clientsByToken.entrySet().stream()
                .map(entry -> new DeclaredToken(entry.getValue().alias(), entry.getKey(), entry.getValue(), TokenRank.CURRENT)).toList());
    }

    /** Admission whose quota follows the system clock. */
    static Admitter admitter(AdmissionGate gate, Duration maxWait, Duration maxTotal) {
        return new Admitter(gate, new ClientQuota(System::nanoTime), maxWait, maxTotal);
    }
}
