package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Load that a request starts, and the slot it keeps (CHM-01, CHM-02). */
@Timeout(20)
class ModelLoadsTest {

    private static final Duration MAX_WAIT = Duration.ofMillis(50);
    private static final Duration SHORT = Duration.ofMillis(150);
    private static final Duration LONG = Duration.ofSeconds(10);
    private static final Client ARGOS = TestClients.client("argos", TestClients.COMMON, SummarizeUseCase.OPERATION);

    /** A thread in a timed wait reports one or the other, depending on the JDK 21 update. */
    private static final Set<Thread.State> PARKED = EnumSet.of(Thread.State.WAITING, Thread.State.TIMED_WAITING);

    /** Engine whose load ends when the test says so. */
    private static final class ColdEngine implements InferencePort {
        private final CountDownLatch loading = new CountDownLatch(1);
        private final CountDownLatch end = new CountDownLatch(1);
        private final AtomicInteger loads = new AtomicInteger();
        private final AtomicInteger inferences = new AtomicInteger();
        private volatile RuntimeException failure;
        private volatile boolean ignoresTheInterruption;
        private volatile boolean interrupted;
        /** Thread that an interrupted load lets wait before it ends, or null. */
        private volatile Thread closing;
        private volatile boolean loaded;
        private volatile Thread worker;
        private volatile Duration limitOfTheLoad;

        @Override
        public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loadingOfTheRequest)
                throws InterruptedException {
            loadingOfTheRequest.await(modelLoad());
            inferences.incrementAndGet();
            return new Answer.Text("résumé");
        }

        @Override
        public boolean reachable(Duration remaining) {
            return true;
        }

        @Override
        public boolean ready(Duration remaining) {
            return true;
        }

        @Override
        public ModelLoad modelLoad() {
            return new ModelLoad() {

                @Override
                public boolean done(Duration remaining) {
                    return loaded;
                }

                @Override
                public void run(Duration limit) throws InterruptedException {
                    worker = Thread.currentThread();
                    limitOfTheLoad = limit;
                    loads.incrementAndGet();
                    loading.countDown();
                    awaitEnd();
                    if (failure != null) {
                        throw failure;
                    }
                    loaded = true;
                }
            };
        }

        private void awaitEnd() throws InterruptedException {
            while (true) {
                try {
                    end.await();
                    return;
                } catch (InterruptedException e) {
                    interrupted = true;
                    if (!ignoresTheInterruption) {
                        while (closing != null && !PARKED.contains(closing.getState()) && end.getCount() > 0) {
                            Thread.sleep(2);
                        }
                        throw e;
                    }
                }
            }
        }
    }

    private final ColdEngine engine = new ColdEngine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private Admitter admitter;

    @AfterEach
    void stop() {
        engine.end.countDown();
        if (admitter != null) {
            admitter.close();
        }
    }

    private SummarizeUseCase useCase(Duration maxTotal) {
        admitter = TestClients.admitter(gate, MAX_WAIT, maxTotal);
        return new SummarizeUseCase(TestClients.policy(Map.of("jeton-fictif-jeton-fictif-jeton-fictif", ARGOS)), admitter, engine);
    }

    private static Code refusal(SummarizeUseCase useCase) {
        return assertThrows(GatewayFailure.class, () -> useCase.execute(ARGOS, "texte", null, System.nanoTime())).code();
    }

    @Test
    void CHM_01_S1_S2_CHM_02_S1_aLoadOutlivesItsRequestAndServesTheNextOne() throws InterruptedException {
        SummarizeUseCase useCase = useCase(SHORT);
        assertEquals(Code.TIMEOUT, refusal(useCase));
        assertEquals(TestClients.LOAD_TIMEOUT, engine.limitOfTheLoad);
        assertEquals(1, gate.active(), "the load keeps the slot");
        assertEquals(Code.BUSY, refusal(useCase));
        assertFalse(engine.interrupted);
        engine.end.countDown();
        await(() -> gate.active() == 0);
        useCase.execute(ARGOS, "texte", null, System.nanoTime());
        assertEquals(1, engine.loads.get());
        assertEquals(1, engine.inferences.get());
        assertEquals(0, gate.active());
    }

    @Test
    void servesTheRequestWhoseLoadEndsInTime() throws InterruptedException {
        engine.end.countDown();
        useCase(LONG).execute(ARGOS, "texte", null, System.nanoTime());
        assertEquals(1, engine.loads.get());
        assertEquals(1, engine.inferences.get());
        await(() -> gate.active() == 0);
    }

    /** The total time does not fit a count of nanoseconds. */
    @Test
    void servesARequestWithAnExtremeTotalTime() throws InterruptedException {
        engine.end.countDown();
        useCase(Duration.ofDays(200_000)).execute(ARGOS, "texte", null, System.nanoTime());
        assertEquals(1, engine.inferences.get());
        await(() -> gate.active() == 0);
    }

    @Test
    void CHM_01_S3_CHM_02_S2_aLoadOutlivesItsClientThenGivesTheSlotToTheNextRequest() throws Exception {
        SummarizeUseCase useCase = useCase(LONG);
        CompletableFuture<Boolean> left = new CompletableFuture<>();
        Thread client = Thread.ofVirtual().start(() -> {
            try {
                useCase.execute(ARGOS, "texte", null, System.nanoTime());
                left.complete(false);
            } catch (InterruptedException e) {
                left.complete(true);
            }
        });
        engine.loading.await();
        client.interrupt();
        assertTrue(left.get());
        assertEquals(1, gate.active());
        assertFalse(engine.interrupted);
        CompletableFuture<AdmissionGate.Permit> next = new CompletableFuture<>();
        Thread.ofVirtual().start(() -> {
            try {
                next.complete(gate.acquire(LONG));
            } catch (InterruptedException e) {
                next.completeExceptionally(e);
            }
        });
        await(() -> gate.queued() == 1);
        assertFalse(next.isDone());
        engine.end.countDown();
        next.get().close();
        assertEquals(0, engine.inferences.get());
        assertEquals(0, gate.active());
    }

    @Test
    void CHM_01_S4_loadsNothingWhenTheModelIsInMemory() throws InterruptedException {
        engine.loaded = true;
        useCase(LONG).execute(ARGOS, "texte", null, System.nanoTime());
        assertEquals(0, engine.loads.get());
        assertEquals(1, engine.inferences.get());
    }

    @Test
    void CHM_01_S5_aRefusedLoadEndsTheRequestOnceAndFreesTheSlot() throws InterruptedException {
        engine.failure = new GatewayFailure(Code.BAD_RESPONSE);
        engine.end.countDown();
        assertEquals(Code.BAD_RESPONSE, refusal(useCase(LONG)), "the failure of the load is the one of the request");
        assertEquals(1, engine.loads.get());
        assertEquals(0, engine.inferences.get());
        await(() -> gate.active() == 0);
    }

    @Test
    void anUnexpectedFailureOfALoadFreesTheSlotToo() throws InterruptedException {
        engine.failure = new IllegalStateException("synthetic");
        engine.end.countDown();
        SummarizeUseCase useCase = useCase(LONG);
        List<String> lines = PromptStrategyContractTest.capture(() -> assertEquals(Code.UNAVAILABLE, refusal(useCase)));
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("model load operation=summary outcome=UNAVAILABLE ")), lines.toString());
        await(() -> gate.active() == 0);
    }

    @Test
    void startsNoLoadOnceClosed() {
        SummarizeUseCase useCase = useCase(LONG);
        admitter.close();
        assertEquals(Code.UNAVAILABLE, refusal(useCase));
        assertEquals(0, engine.loads.get());
        assertEquals(0, gate.active());
    }

    @Test
    void closeInterruptsTheLoadsWaitsForTheirEndAndFreesTheirSlot() {
        assertEquals(Code.TIMEOUT, refusal(useCase(SHORT)));
        engine.closing = Thread.currentThread();
        admitter.close();
        assertTrue(engine.interrupted);
        assertFalse(engine.worker.isAlive());
        assertEquals(0, gate.active());
    }

    @Test
    void closeGivesUpOnALoadThatIgnoresTheInterruption() {
        engine.ignoresTheInterruption = true;
        assertEquals(Code.TIMEOUT, refusal(useCase(SHORT)));
        long start = System.nanoTime();
        admitter.close();
        assertTrue(System.nanoTime() - start < Duration.ofSeconds(5).toNanos());
        assertTrue(engine.worker.isAlive());
    }

    @Test
    void anInterruptedCloseKeepsTheInterruption() {
        engine.ignoresTheInterruption = true;
        assertEquals(Code.TIMEOUT, refusal(useCase(SHORT)));
        Thread.currentThread().interrupt();
        admitter.close();
        assertTrue(Thread.interrupted());
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "condition not met in time");
            Thread.sleep(2);
        }
    }
}
