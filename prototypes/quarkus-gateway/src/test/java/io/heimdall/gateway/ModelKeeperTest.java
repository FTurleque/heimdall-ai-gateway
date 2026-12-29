package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class ModelKeeperTest {

    private static final Duration PERIOD = Duration.ofMillis(5);
    private static final Duration WARM_UP = Duration.ofSeconds(5);

    private final AdmissionGate gate = new AdmissionGate(1);
    private volatile ModelKeeper.Recovery recovery = () -> false;

    private class StubEngine implements InferencePort {

        final AtomicInteger loads = new AtomicInteger();
        final AtomicInteger inferences = new AtomicInteger();
        final Semaphore answers = new Semaphore(0);
        volatile GatewayFailure.Code failure;
        volatile boolean loaded = true;
        volatile boolean held = true;
        volatile boolean stopped;
        final AtomicInteger looks = new AtomicInteger();
        final List<Duration> limits = new CopyOnWriteArrayList<>();
        final Set<Integer> activeDuringLoads = ConcurrentHashMap.newKeySet();
        volatile String text;
        volatile int activeDuringInference;
        volatile int loadsAtLastInference;

        @Override
        public Answer summarize(String content, OutputSchema schema, Duration remaining, ModelLoading loading) throws InterruptedException {
            text = content;
            activeDuringInference = gate.active();
            loadsAtLastInference = loads.get();
            inferences.incrementAndGet();
            answers.acquire();
            answers.release();
            if (failure != null) {
                throw new GatewayFailure(failure);
            }
            return new Answer.Text("Trois faits.");
        }

        @Override
        public boolean reachable(Duration remaining) {
            return true;
        }

        @Override
        public boolean ready(Duration remaining) {
            return held;
        }

        @Override
        public ModelLoad modelLoad() {
            return new ModelLoad() {

                @Override
                public boolean done(Duration remaining) {
                    looks.incrementAndGet();
                    if (stopped) {
                        throw new GatewayFailure(GatewayFailure.Code.UNAVAILABLE);
                    }
                    return loaded;
                }

                @Override
                public void run(Duration limit) throws InterruptedException {
                    limits.add(limit);
                    activeDuringLoads.add(gate.active());
                    load();
                }
            };
        }

        void load() throws InterruptedException {
            loads.incrementAndGet();
        }
    }

    @Test
    void isNotReadyUntilAWarmUpInferenceSucceeds() throws InterruptedException {
        StubEngine engine = new StubEngine();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.inferences.get() == 1);
            assertFalse(keeper.ready(Duration.ofSeconds(1)));
            assertEquals(ModelKeeper.WARM_UP_TEXT, engine.text);
            assertEquals(1, engine.activeDuringInference);
            engine.answers.release();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
            assertEquals(0, gate.active());
        }
    }

    /** Neither delay fits a count of nanoseconds. */
    @Test
    void warmsUpWithExtremeDelaysAndFreesTheSlot() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        Duration extreme = Duration.ofDays(200_000);
        try (ModelKeeper keeper = new ModelKeeper(engine, gate, extreme, extreme, recovery)) {
            keeper.start();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
            assertEquals(List.of(extreme), engine.limits);
            await(() -> gate.active() == 0);
        }
    }

    /** A refused warm-up is tried again at once when its recovery succeeds, without the active slot, and only then. */
    @Test
    void retriesAtOnceOnlyAfterARecovery() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.failure = GatewayFailure.Code.UNAVAILABLE;
        engine.answers.release();
        AtomicInteger recoveries = new AtomicInteger();
        List<Integer> active = new CopyOnWriteArrayList<>();
        recovery = () -> {
            active.add(gate.active());
            if (recoveries.incrementAndGet() < 3) {
                return false;
            }
            engine.failure = null;
            return true;
        };
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
            await(() -> engine.loads.get() >= 5);
            assertEquals(4, engine.inferences.get());
            assertEquals(3, engine.loadsAtLastInference, "the last warm-up follows its recovery, without a new period");
            assertEquals(List.of(0, 0, 0), active);
        }
    }

    @Test
    void retriesAFailedWarmUpAndStaysNotReady() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.failure = GatewayFailure.Code.TIMEOUT;
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.inferences.get() >= 2);
            assertFalse(keeper.ready(Duration.ofSeconds(1)));
            engine.failure = null;
            await(() -> keeper.ready(Duration.ofSeconds(1)));
        }
    }

    @Test
    void warmsUpOnceThenOnlyKeepsTheModelLoaded() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.loads.get() >= 4);
            assertEquals(1, engine.inferences.get());
            assertEquals(Set.of(1), engine.activeDuringLoads, "every load holds the active slot");
            assertEquals(WARM_UP, engine.limits.getFirst());
            assertTrue(engine.limits.getLast().compareTo(Duration.ofSeconds(2)) <= 0, "an extension never holds the slot for long");
        }
    }

    /** RDY-04 with it: an evicted model comes back with the next summary, and the service still serves. */
    @Test
    void CHM_03_S1_neverLoadsAnEvictedModelWithoutARequest() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        engine.loaded = false;
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.looks.get() >= 5);
            assertEquals(1, engine.loads.get(), "the warm-up only");
            assertTrue(keeper.ready(Duration.ofSeconds(1)));
            engine.loaded = true;
            await(() -> engine.loads.get() >= 3);
        }
    }

    @Test
    void CHM_03_S3_leavesTheEngineAloneWhileARequestRuns() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.loads.get() >= 2);
            try (AdmissionGate.Permit request = gate.acquire(WARM_UP)) {
                int loads = engine.loads.get();
                int looks = engine.looks.get();
                Thread.sleep(PERIOD.multipliedBy(20));
                assertEquals(loads, engine.loads.get());
                assertEquals(looks, engine.looks.get());
                assertEquals(0, gate.queued());
                assertTrue(keeper.ready(Duration.ofSeconds(1)));
            }
            int loads = engine.loads.get();
            await(() -> engine.loads.get() > loads);
        }
    }

    @Test
    void RDY_05_isNotReadyOnceTheEngineLostTheRuntime() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
            engine.held = false;
            assertFalse(keeper.ready(Duration.ofSeconds(1)));
        }
    }

    @Test
    void RDY_06_warmsUpAgainAfterTheEngineStopped() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
            engine.answers.drainPermits();
            engine.stopped = true;
            await(() -> engine.inferences.get() == 2);
            assertFalse(keeper.ready(Duration.ofSeconds(1)), "not before a new warm-up succeeds");
            engine.stopped = false;
            engine.answers.release();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
        }
    }

    @Test
    void waitsForARunningRequestBeforeWarmingUp() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine); AdmissionGate.Permit request = gate.acquire(Duration.ZERO)) {
            keeper.start();
            await(() -> gate.queued() == 1);
            assertEquals(0, engine.inferences.get());
            request.close();
            await(() -> keeper.ready(Duration.ofSeconds(1)));
        }
    }

    @Test
    void closesBeforeItStarts() {
        ModelKeeper keeper = keeper(new StubEngine());
        keeper.close();
        assertFalse(keeper.ready(Duration.ofSeconds(1)));
    }

    @Test
    void closeWaitsForTheEndOfTheWorker() throws InterruptedException {
        StubbornEngine engine = new StubbornEngine();
        ModelKeeper keeper = started(engine);
        engine.releaseOnInterruption = true;
        keeper.close();
        assertFalse(engine.worker.isAlive());
    }

    @Test
    void closeGivesUpOnALoadThatIgnoresTheInterruption() throws InterruptedException {
        StubbornEngine engine = new StubbornEngine();
        ModelKeeper keeper = started(engine);
        try {
            long start = System.nanoTime();
            keeper.close();
            assertTrue(System.nanoTime() - start < Duration.ofSeconds(5).toNanos());
            assertTrue(engine.worker.isAlive());
        } finally {
            engine.released = true;
        }
    }

    @Test
    void anInterruptedCloseKeepsTheInterruption() throws InterruptedException {
        StubbornEngine engine = new StubbornEngine();
        ModelKeeper keeper = started(engine);
        try {
            Thread.currentThread().interrupt();
            keeper.close();
            assertTrue(Thread.interrupted());
        } finally {
            engine.released = true;
        }
    }

    /** Ignores the interruption: its load ends when released, or a moment after the interruption when told so. */
    private final class StubbornEngine extends StubEngine {

        private static final long DELAY_NANOS = 50_000_000;

        final CountDownLatch loading = new CountDownLatch(1);
        volatile Thread worker;
        volatile boolean released;
        volatile boolean releaseOnInterruption;

        @Override
        void load() {
            worker = Thread.currentThread();
            loading.countDown();
            while (!released && !(releaseOnInterruption && worker.isInterrupted())) {
                Thread.onSpinWait();
            }
            long end = System.nanoTime() + DELAY_NANOS;
            while (System.nanoTime() < end) {
                Thread.onSpinWait();
            }
        }
    }

    private ModelKeeper started(StubbornEngine engine) throws InterruptedException {
        ModelKeeper keeper = keeper(engine);
        keeper.start();
        engine.loading.await();
        return keeper;
    }

    private ModelKeeper keeper(StubEngine engine) {
        return new ModelKeeper(engine, gate, PERIOD, WARM_UP, recovery);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "condition not met in time");
            Thread.sleep(2);
        }
    }
}
