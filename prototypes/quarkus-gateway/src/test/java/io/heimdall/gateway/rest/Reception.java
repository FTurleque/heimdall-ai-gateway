package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.RequestMetrics.Measure;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.TokenRank;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** One application, its admission and its counters, for a resource called without a server. */
final class Reception {

    static final String AUTHORIZATION = "Bearer jeton-fictif-jeton-fictif-jeton-fictif";
    static final String TIMING = "queue;dur=\\d+\\.\\d{3}, engine;dur=\\d+\\.\\d{3}";

    final RequestMetrics metrics = new RequestMetrics(Instant.EPOCH);
    final Admitter admitter = new Admitter(new AdmissionGate(1), new ClientQuota(System::nanoTime), metrics, Duration.ofSeconds(1),
            Duration.ofSeconds(5), Duration.ofSeconds(5));
    final ClientPolicy clients;

    Reception(String operation) {
        Client argos = new Client("argos", Set.of(operation), new ClientLimits(4, 600));
        clients = new ClientPolicy(List.of(new DeclaredToken("argos", AUTHORIZATION.substring("Bearer ".length()), argos, TokenRank.CURRENT)));
    }

    /** Outcomes counted, in alphabetical order, each with its count. */
    List<String> outcomes() {
        return metrics.snapshot().requests().stream().map(Reception::outcome).toList();
    }

    private static String outcome(Measure measure) {
        return measure.client() + " " + measure.operation() + " " + measure.outcome() + " " + measure.count();
    }

    static byte[] bytes(String body) {
        return body.getBytes(StandardCharsets.UTF_8);
    }

    /** The same JSON value in a body of {@code size} bytes. */
    static byte[] padded(String body, int size) {
        return bytes(body + " ".repeat(size - bytes(body).length));
    }
}
