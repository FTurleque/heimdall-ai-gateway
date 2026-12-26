package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;
import java.util.List;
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
    private volatile ModelKeeper.Preparation preparation = () -> { };

    private class StubEngine implements InferencePort {

        final AtomicInteger loads = new AtomicInteger();
        final AtomicInteger inferences = new AtomicInteger();
        final Semaphore answers = new Semaphore(0);
        volatile GatewayFailure.Code failure;
        volatile boolean loaded = true;
        volatile String text;
        volatile int activeDuringInference;

        @Override
        public Answer summarize(String content, OutputSchema schema, Duration remaining) throws InterruptedException {
            text = content;
            activeDuringInference = gate.active();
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
            return loaded;
        }

        @Override
        public void load() {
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

    /** The preparation runs on a loaded model, before each warm-up and outside the active slot, and no longer once ready. */
    @Test
    void preparesEachWarmUpOutsideTheActiveSlot() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.failure = GatewayFailure.Code.TIMEOUT;
        engine.answers.release();
        AtomicInteger prepared = new AtomicInteger();
        List<String> misplaced = new CopyOnWriteArrayList<>();
        preparation = () -> {
            if (engine.loads.get() != prepared.incrementAndGet() || engine.inferences.get() != prepared.get() - 1 || gate.active() != 0) {
                misplaced.add("preparation " + prepared.get());
            }
        };
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.inferences.get() >= 2);
            engine.failure = null;
            await(() -> keeper.ready(Duration.ofSeconds(1)));
            int before = prepared.get();
            int loads = engine.loads.get();
            await(() -> engine.loads.get() >= loads + 2);
            assertEquals(before, prepared.get());
            assertEquals(List.of(), misplaced);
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
            engine.loaded = false;
            assertFalse(keeper.ready(Duration.ofSeconds(1)));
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
        public void load() {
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
        return new ModelKeeper(engine, gate, PERIOD, WARM_UP, preparation);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "condition not met in time");
            Thread.sleep(2);
        }
    }
}
