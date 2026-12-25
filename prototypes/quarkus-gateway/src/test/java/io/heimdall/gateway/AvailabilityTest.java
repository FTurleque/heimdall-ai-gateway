package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.Availability;
import io.heimdall.gateway.application.Availability.States;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.VectorPolicy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** State of each operation, on an engine that computes nothing for it. */
@Timeout(10)
class AvailabilityTest {

    private static final class Engine implements InferencePort, EmbeddingPort {
        private volatile boolean reachable = true;
        private volatile boolean loaded = true;
        private boolean holdsTheVectorModel = true;
        private boolean interrupted;
        private int identities;

        @Override
        public Answer summarize(String text, OutputSchema schema, Duration remaining) {
            assertEquals(ModelKeeper.WARM_UP_TEXT, text, "no inference but the warm-up");
            return new Answer.Text("résumé");
        }

        @Override
        public boolean reachable() {
            return reachable;
        }

        @Override
        public boolean ready() {
            return loaded;
        }

        @Override
        public void load() {
            // Nothing to load.
        }

        @Override
        public EngineIdentity identity(Duration remaining) throws InterruptedException {
            identities++;
            if (interrupted) {
                throw new InterruptedException();
            }
            if (!holdsTheVectorModel) {
                throw new GatewayFailure(GatewayFailure.Code.UNAVAILABLE);
            }
            return new EngineIdentity("ollama", "0.32.0", "sha256:" + "a".repeat(64));
        }

        @Override
        public List<List<Double>> embed(List<String> texts, Duration remaining) {
            throw new AssertionError("the state asks for no vector");
        }
    }

    private static final GenerationRoutes USAGES =
            new GenerationRoutes(Map.of("argos", Map.of(), "minos", Map.of("fiche", GenerationRoute.base("local:7b", 8_192, 400))));

    private final Engine engine = new Engine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private final ModelKeeper keeper = new ModelKeeper(engine, gate, Duration.ofMillis(5), Duration.ofSeconds(5));

    @BeforeEach
    void warmUp() throws InterruptedException {
        keeper.start();
        while (!keeper.ready()) {
            Thread.sleep(2);
        }
    }

    @AfterEach
    void stop() {
        keeper.close();
    }

    @Test
    void tellsEveryOperationReady() {
        assertEquals(new States(true, true, true), availability(true, USAGES).states());
    }

    @Test
    void OBS_04_S1_tellsVectorsUnavailableWithoutAPolicy() {
        assertEquals(new States(true, false, true), availability(false, USAGES).states());
        assertEquals(0, engine.identities);
    }

    @Test
    void tellsVectorsUnavailableWhenTheEngineDoesNotHoldTheirModel() {
        engine.holdsTheVectorModel = false;
        assertEquals(new States(true, false, true), availability(true, USAGES).states());
    }

    @Test
    void tellsGenerationUnavailableWithoutADeclaredUsage() {
        assertEquals(new States(true, true, false), availability(true, new GenerationRoutes(Map.of("argos", Map.of()))).states());
        assertEquals(new States(true, true, false), availability(true, new GenerationRoutes(Map.of())).states());
    }

    @Test
    void OBS_04_S2_tellsTheSummaryUnavailableAlone() {
        engine.loaded = false;
        assertEquals(new States(false, true, true), availability(true, USAGES).states());
    }

    @Test
    void OBS_04_S4_asksAnEngineOutOfReachOnceOnly() {
        engine.reachable = false;
        assertEquals(new States(false, false, false), availability(true, USAGES).states());
        assertEquals(0, engine.identities);
    }

    @Test
    void keepsTheInterruptionOfAReaderThatLeft() {
        engine.interrupted = true;
        assertEquals(new States(true, false, true), availability(true, USAGES).states());
        assertTrue(Thread.interrupted());
    }

    private Availability availability(boolean vectorPolicy, GenerationRoutes routes) {
        VectorPolicy policy = new VectorPolicy("embed:latest", "0.32.0", Set.of());
        EmbedUseCase vectors = new EmbedUseCase(TestClients.policy(Map.of()),
                TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                vectorPolicy ? Optional.of(new EmbedUseCase.Engine(policy, engine)) : Optional.empty());
        return new Availability(engine, keeper, vectors, routes);
    }
}
