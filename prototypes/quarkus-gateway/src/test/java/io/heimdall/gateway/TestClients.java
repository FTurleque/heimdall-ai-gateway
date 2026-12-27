package io.heimdall.gateway;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.TokenRank;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

/** Fictitious applications and their admission, for tests without a server. */
final class TestClients {

    /** Common values of the shipped configuration (ARCH-008). */
    static final ClientLimits COMMON = new ClientLimits(4, 600);

    /** Longest load of a model. */
    static final Duration LOAD_TIMEOUT = Duration.ofMinutes(5);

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
        return admitter(gate, new RequestMetrics(Instant.EPOCH), maxWait, maxTotal);
    }

    /** Admission whose quota follows the system clock and whose durations go to {@code metrics}. */
    static Admitter admitter(AdmissionGate gate, RequestMetrics metrics, Duration maxWait, Duration maxTotal) {
        return new Admitter(gate, new ClientQuota(System::nanoTime), metrics, maxWait, maxTotal, LOAD_TIMEOUT);
    }
}
