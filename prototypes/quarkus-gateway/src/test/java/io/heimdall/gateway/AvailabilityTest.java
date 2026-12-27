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
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.VectorPolicy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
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
        private boolean silent;
        /** Identity of the engine, or null when no question about it is expected. */
        private EngineIdentity identity;
        private boolean interrupted;
        /** Thread of the last question about the vector model. */
        private volatile Thread reader;
        private final AtomicInteger searches = new AtomicInteger();
        /** Time left at each question of a reading, in their order. */
        private final List<Duration> limits = new CopyOnWriteArrayList<>();
        private final AtomicInteger readings = new AtomicInteger();
        /** Keeps the engine silent until it is open. */
        private volatile CountDownLatch answers = new CountDownLatch(0);

        @Override
        public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) {
            assertEquals(ModelKeeper.WARM_UP_TEXT, text, "no inference but the warm-up");
            return new Answer.Text("résumé");
        }

        @Override
        public boolean reachable(Duration remaining) {
            readings.incrementAndGet();
            limits.add(remaining);
            try {
                answers.await();
                // The next question has less time left.
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return reachable;
        }

        @Override
        public boolean ready(Duration remaining) {
            limits.add(remaining);
            return loaded;
        }

        @Override
        public ModelLoad modelLoad() {
            return TestLoads.IN_MEMORY;
        }

        @Override
        public boolean holdsModel(Duration remaining) throws InterruptedException {
            searches.incrementAndGet();
            reader = Thread.currentThread();
            limits.add(remaining);
            if (interrupted) {
                throw new InterruptedException();
            }
            if (silent) {
                throw new GatewayFailure(GatewayFailure.Code.TIMEOUT);
            }
            return holdsTheVectorModel;
        }

        @Override
        public EngineIdentity identity(Duration remaining) {
            if (identity == null) {
                throw new AssertionError("the state asks for the model only");
            }
            if (silent) {
                throw new GatewayFailure(GatewayFailure.Code.TIMEOUT);
            }
            return identity;
        }

        @Override
        public List<List<Double>> embed(List<String> texts, Duration remaining) {
            throw new AssertionError("the state asks for no vector");
        }
    }

    private static final GenerationRoutes USAGES =
            new GenerationRoutes(Map.of("argos", Map.of(), "minos", Map.of("fiche", TestRoutes.base("local:7b", 8_192, 400))));

    private final Engine engine = new Engine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private final ModelKeeper keeper = new ModelKeeper(engine, gate, Duration.ofMillis(5), Duration.ofSeconds(5), () -> false);

    @BeforeEach
    void warmUp() throws InterruptedException {
        keeper.start();
        while (!keeper.ready(Duration.ofSeconds(1))) {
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
        assertEquals(0, engine.searches.get());
    }

    @Test
    void tellsVectorsUnavailableWhenTheEngineDoesNotHoldTheirModel() {
        engine.holdsTheVectorModel = false;
        assertEquals(new States(true, false, true), availability(true, USAGES).states());
    }

    @Test
    void VEC_12_tellsTheVectorsOfAProfileReadyOnlyOnTheRuntimeItWasQualifiedWith() {
        VectorPolicy policy = VectorPolicy.of(TestProfiles.embedding(2, "0.32.0"), "0.32.0", Set.of());
        Availability availability = availability(Optional.of(policy), USAGES);
        engine.identity = new EngineIdentity("ollama", "0.32.0", "sha256:" + TestProfiles.DIGEST);
        assertEquals(new States(true, true, true), availability.states());
        engine.identity = new EngineIdentity("ollama", "0.31.9", "sha256:" + TestProfiles.DIGEST);
        assertEquals(new States(true, false, true), availability.states());
        engine.identity = new EngineIdentity("ollama", "0.32.0", "sha256:" + "b".repeat(64));
        assertEquals(new States(true, false, true), availability.states());
        engine.identity = new EngineIdentity("ollama", "0.32.0", "sha256:" + TestProfiles.DIGEST);
        engine.silent = true;
        assertEquals(new States(true, false, true), availability.states());
        assertEquals(0, engine.searches.get());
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
        assertEquals(0, engine.searches.get());
    }

    @Test
    void tellsVectorsUnavailableWhenTheEngineStaysSilent() {
        engine.silent = true;
        assertEquals(new States(true, false, true), availability(true, USAGES).states());
    }

    @Test
    void tellsVectorsUnavailableWhenTheReadingIsInterruptedAndKeepsTheInterruption() {
        engine.interrupted = true;
        assertEquals(new States(true, false, true), availability(true, USAGES).states());
        assertTrue(engine.reader.isInterrupted());
    }

    @Test
    void OBS_04_S5_sharesOneTimeLimitBetweenAllTheQuestions() {
        engine.limits.clear();
        availability(true, USAGES).states();
        assertEquals(3, engine.limits.size());
        assertEquals(Duration.ofSeconds(3), Availability.READING_TIMEOUT);
        assertTrue(engine.limits.get(0).compareTo(Availability.READING_TIMEOUT) <= 0);
        assertTrue(engine.limits.get(1).compareTo(engine.limits.get(0).minusMillis(19)) <= 0, engine.limits::toString);
        assertTrue(engine.limits.get(2).compareTo(engine.limits.get(1)) < 0, engine.limits::toString);
        assertTrue(engine.limits.get(2).isPositive());
    }

    @Test
    void OBS_04_S5_simultaneousProbesShareOneReadingAndTheNextOneReadsAgain() throws InterruptedException {
        Availability availability = availability(true, USAGES);
        engine.answers = new CountDownLatch(1);
        List<States> read = new CopyOnWriteArrayList<>();
        List<Thread> probes = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            probes.add(Thread.ofPlatform().start(() -> read.add(availability.states())));
        }
        for (Thread probe : probes) {
            while (probe.getState() != Thread.State.WAITING) {
                Thread.sleep(2);
            }
        }
        // The probes may all wait before the thread of the reading asks its first question.
        while (engine.readings.get() == 0) {
            Thread.sleep(2);
        }
        assertEquals(1, engine.readings.get());
        engine.answers.countDown();
        for (Thread probe : probes) {
            probe.join();
        }
        assertEquals(Collections.nCopies(5, new States(true, true, true)), read);
        engine.reachable = false;
        assertEquals(new States(false, false, false), availability.states());
        assertEquals(2, engine.readings.get());
    }

    private Availability availability(boolean vectorPolicy, GenerationRoutes routes) {
        return availability(vectorPolicy ? Optional.of(VectorPolicy.base("embed:latest", "0.32.0", Set.of())) : Optional.empty(), routes);
    }

    private Availability availability(Optional<VectorPolicy> policy, GenerationRoutes routes) {
        EmbedUseCase vectors = new EmbedUseCase(TestClients.policy(Map.of()),
                TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                policy.map(approved -> new EmbedUseCase.Engine(approved, engine)));
        return new Availability(engine, keeper, vectors, routes);
    }
}
