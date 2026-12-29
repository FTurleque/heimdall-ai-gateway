package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.TestRoutes;
import io.heimdall.gateway.application.Availability;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.Operations;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Status and body of the probes: the status is that of the summary alone (OBS-04). */
@Timeout(10)
class HealthResourceTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final Map<String, GenerationRoute> USAGES = Map.of("fiche", TestRoutes.base("local:7b", 4_096, 128));

    @Test
    void isAliveWithoutAnyEngine() {
        assertEquals(200, new HealthResource(null).live().getStatus());
    }

    @Test
    void isUnavailableForTheSummaryEvenWhenTheGenerationIsReady() {
        try (ModelKeeper cold = keeper(new LocalEngine())) {
            Response response = resource(new LocalEngine(), cold, Map.of("argos", USAGES)).ready();
            assertEquals(503, response.getStatus());
            assertEquals(MediaType.APPLICATION_JSON_TYPE, response.getMediaType());
            assertEquals(Map.of("summary", "unavailable", "vectors", "unavailable", "generation", "ready"), response.getEntity());
        }
    }

    @Test
    void isReadyOnceTheSummaryIs() throws InterruptedException {
        LocalEngine engine = new LocalEngine();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            long deadline = System.nanoTime() + ENOUGH.toNanos();
            while (!keeper.ready(ENOUGH)) {
                assertTrue(System.nanoTime() < deadline, "never ready");
                Thread.sleep(5);
            }
            Response response = resource(engine, keeper, Map.of()).ready();
            assertEquals(200, response.getStatus());
            assertEquals(Map.of("summary", "ready", "vectors", "unavailable", "generation", "unavailable"), response.getEntity());
        }
    }

    private static ModelKeeper keeper(LocalEngine engine) {
        return new ModelKeeper(engine, new AdmissionGate(1), Duration.ofHours(1), ENOUGH, () -> false);
    }

    private static HealthResource resource(LocalEngine engine, ModelKeeper keeper, Map<String, Map<String, GenerationRoute>> routes) {
        Reception reception = new Reception(Operations.VECTORS);
        return new HealthResource(new Availability(engine, keeper, new EmbedUseCase(reception.clients, reception.admitter, Optional.empty()),
                new GenerationRoutes(routes)));
    }
}
