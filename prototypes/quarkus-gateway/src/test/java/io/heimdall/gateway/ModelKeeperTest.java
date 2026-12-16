package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.SummaryFailure;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

class ModelKeeperTest {

    private static final Duration PERIOD = Duration.ofMillis(5);
    private static final Duration WARM_UP = Duration.ofSeconds(5);

    private final AdmissionGate gate = new AdmissionGate(1, 4);

    private final class StubEngine implements InferencePort {

        final AtomicInteger loads = new AtomicInteger();
        final AtomicInteger inferences = new AtomicInteger();
        final Semaphore answers = new Semaphore(0);
        volatile SummaryFailure.Code failure;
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
                throw new SummaryFailure(failure);
            }
            return new Answer.Text("Trois faits.");
        }

        @Override
        public boolean ready() {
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
            assertFalse(keeper.ready());
            assertEquals(ModelKeeper.WARM_UP_TEXT, engine.text);
            assertEquals(1, engine.activeDuringInference);
            engine.answers.release();
            await(keeper::ready);
            assertEquals(0, gate.active());
        }
    }

    @Test
    void retriesAFailedWarmUpAndStaysNotReady() throws InterruptedException {
        StubEngine engine = new StubEngine();
        engine.failure = SummaryFailure.Code.TIMEOUT;
        engine.answers.release();
        try (ModelKeeper keeper = keeper(engine)) {
            keeper.start();
            await(() -> engine.inferences.get() >= 2);
            assertFalse(keeper.ready());
            engine.failure = null;
            await(keeper::ready);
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
            assertFalse(keeper.ready());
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
            await(keeper::ready);
        }
    }

    private ModelKeeper keeper(StubEngine engine) {
        return new ModelKeeper(engine, gate, PERIOD, WARM_UP);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "condition not met in time");
            Thread.sleep(2);
        }
    }
}
