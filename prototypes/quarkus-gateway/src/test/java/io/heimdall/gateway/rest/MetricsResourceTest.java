package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import io.heimdall.gateway.application.RequestMetrics.Load;
import io.heimdall.gateway.application.RequestMetrics.Measure;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.TokenRank;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Reading of the counters, without a server. */
class MetricsResourceTest {

    private final Reception reception = new Reception(Operations.METRICS);

    @Test
    void publishesTheCountersThenCountsItsOwnReading() throws InterruptedException {
        Client other = new Client("minos", Set.of(Operations.SUMMARY), new ClientLimits(4, 600));
        new SummarizeUseCase(reception.clients, reception.admitter, new LocalEngine(true, loading -> Thread.sleep(20))).execute(other, "Texte.", null, System.nanoTime());
        reception.metrics.record("minos", Operations.SUMMARY, "OK");

        Response response = read(reception.clients);

        assertEquals(200, response.getStatus());
        Map<?, ?> body = assertInstanceOf(Map.class, response.getEntity());
        assertEquals(Set.of("since", "requests", "admitted"), body.keySet());
        assertEquals("1970-01-01T00:00:00Z", body.get("since"));
        assertEquals(List.of(new Measure("minos", "summary", "OK", 1)), body.get("requests"));
        Map<?, ?> load = assertInstanceOf(Map.class, assertInstanceOf(List.class, body.get("admitted")).getFirst());
        Load measured = reception.metrics.snapshot().admitted().getFirst();
        assertEquals(Map.of("client", "minos", "operation", "summary", "count", 1L, "queuedMs", measured.queued().toMillis(), "engineMs",
                measured.engine().toMillis()), load);
        assertEquals(List.of("argos metrics OK 1", "minos summary OK 1"), reception.outcomes());
    }

    @Test
    void refusesAnApplicationWithoutTheRight() {
        String token = Reception.AUTHORIZATION.substring("Bearer ".length());
        Client summaries = new Client("argos", Set.of(Operations.SUMMARY), new ClientLimits(4, 600));
        assertEquals(403, read(new ClientPolicy(List.of(new DeclaredToken("argos", token, summaries, TokenRank.CURRENT)))).getStatus());
        assertEquals(List.of("argos metrics FORBIDDEN 1"), reception.outcomes());
    }

    private Response read(ClientPolicy clients) {
        return new MetricsResource(clients, reception.metrics).read(Reception.AUTHORIZATION, Fakes.openConnection());
    }
}
