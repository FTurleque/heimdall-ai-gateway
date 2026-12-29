package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.RequestMetrics.Load;
import io.heimdall.gateway.application.RequestMetrics.Measure;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Counters and durations, without a server nor an engine. */
@Timeout(10)
class RequestMetricsTest {

    private static final Instant START = Instant.parse("2027-01-04T08:00:00Z");
    private static final Client ARGOS = TestClients.client("argos", new ClientLimits(0, 600), Operations.SUMMARY);
    private static final Client MINOS = TestClients.client("minos", TestClients.COMMON, Operations.SUMMARY);
    private static final long ENGINE_MS = 30;

    /** Summary engine that takes a known time, then answers or fails; it waits for ever when asked to hold. */
    private static final class SlowEngine implements InferencePort {
        private final CountDownLatch started = new CountDownLatch(1);
        private volatile Code failure;
        private volatile boolean hold;

        @Override
        public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) throws InterruptedException {
            started.countDown();
            Thread.sleep(hold ? 60_000 : ENGINE_MS);
            if (failure != null) {
                throw new GatewayFailure(failure);
            }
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
            return TestLoads.IN_MEMORY;
        }
    }

    private final RequestMetrics metrics = new RequestMetrics(START);
    private final AdmissionGate gate = new AdmissionGate(1);
    private final SlowEngine engine = new SlowEngine();
    private final SummarizeUseCase summaries = new SummarizeUseCase(TestClients.policy(Map.of()),
            TestClients.admitter(gate, metrics, Duration.ofMillis(50), Duration.ofSeconds(5)), engine);

    @Test
    void OBS_01_countsByApplicationOperationAndOutcomeInAStableOrder() {
        metrics.record("minos", Operations.VECTORS, RequestMetrics.OK);
        metrics.record("argos", Operations.SUMMARY, RequestMetrics.OK);
        metrics.record("argos", Operations.SUMMARY, "BUSY");
        metrics.record("argos", Operations.GENERATION, RequestMetrics.OK);
        metrics.record("argos", Operations.SUMMARY, RequestMetrics.OK);
        RequestMetrics.Snapshot snapshot = metrics.snapshot();
        assertEquals(START, snapshot.since());
        assertEquals(List.of(new Measure("argos", "generation", "OK", 1), new Measure("argos", "summary", "BUSY", 1),
                new Measure("argos", "summary", "OK", 2), new Measure("minos", "vectors", "OK", 1)), snapshot.requests());
        assertEquals(List.of(), snapshot.admitted());
    }

    @Test
    void aSnapshotDoesNotFollowTheRequestsThatComeAfterIt() {
        metrics.record("argos", Operations.SUMMARY, RequestMetrics.OK);
        RequestMetrics.Snapshot before = metrics.snapshot();
        metrics.record("argos", Operations.SUMMARY, RequestMetrics.OK);
        assertEquals(1, before.requests().getFirst().count());
        assertEquals(2, metrics.snapshot().requests().getFirst().count());
    }

    @Test
    void losesNoSimultaneousRequest() throws InterruptedException {
        List<Thread> requests = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            requests.add(Thread.ofVirtual().start(() -> metrics.record("argos", Operations.SUMMARY, RequestMetrics.OK)));
        }
        for (Thread request : requests) {
            request.join();
        }
        assertEquals(List.of(new Measure("argos", "summary", "OK", 500)), metrics.snapshot().requests());
    }

    @Test
    void OBS_02_S1_addsTheDurationsOfAnAdmittedRequest() throws InterruptedException {
        summaries.execute(MINOS, "a", null, System.nanoTime());
        summaries.execute(ARGOS, "a", null, System.nanoTime());
        SummarizeUseCase.Summary last = summaries.execute(MINOS, "a", null, System.nanoTime());
        List<Load> admitted = metrics.snapshot().admitted();
        assertEquals(List.of("argos", "minos"), admitted.stream().map(Load::client).toList());
        assertEquals(List.of("summary", "summary"), admitted.stream().map(Load::operation).toList());
        assertEquals(List.of(1L, 2L), admitted.stream().map(Load::count).toList());
        assertTrue(admitted.getFirst().engine().toMillis() >= ENGINE_MS, admitted.toString());
        assertTrue(admitted.getLast().engine().compareTo(last.engine().plusMillis(ENGINE_MS)) >= 0, admitted.toString());
        assertTrue(admitted.getLast().engine().toSeconds() < 5, admitted.toString());
        assertEquals(0, gate.active());
    }

    @Test
    void OBS_02_S1_tellsTheWaitApartFromTheEngine() throws InterruptedException {
        AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(1));
        SummarizeUseCase patient = new SummarizeUseCase(TestClients.policy(Map.of()),
                TestClients.admitter(gate, metrics, Duration.ofSeconds(5), Duration.ofSeconds(8)), engine);
        Thread release = Thread.ofVirtual().start(() -> {
            try {
                while (gate.queued() == 0) {
                    Thread.sleep(1);
                }
                Thread.sleep(80);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            running.close();
        });
        SummarizeUseCase.Summary summary = patient.execute(MINOS, "a", null, System.nanoTime());
        release.join();
        Load load = metrics.snapshot().admitted().getFirst();
        assertTrue(load.queued().toMillis() >= 75, load.toString());
        assertEquals(summary.queued(), load.queued());
        assertTrue(load.engine().toMillis() >= ENGINE_MS, load.toString());
    }

    @Test
    void OBS_02_S2_leavesTheDurationsOfARequestRefusedBeforeItsAdmission() throws InterruptedException {
        assertThrows(GatewayFailure.class, () -> summaries.execute(MINOS, " ", null, System.nanoTime()));
        try (AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(1))) {
            // A full queue, then an expired wait.
            assertEquals(Code.BUSY, refusal(ARGOS));
            assertEquals(Code.BUSY, refusal(MINOS));
        }
        assertEquals(List.of(), metrics.snapshot().admitted());
    }

    @Test
    void OBS_02_countsAnAdmittedRequestThatFails() {
        engine.failure = Code.BAD_RESPONSE;
        assertEquals(Code.BAD_RESPONSE, refusal(MINOS));
        Load load = metrics.snapshot().admitted().getFirst();
        assertEquals(1, load.count());
        assertTrue(load.engine().toMillis() >= ENGINE_MS, load.toString());
    }

    @Test
    void OBS_02_countsAnAdmittedRequestWhoseClientLeaves() throws Exception {
        engine.hold = true;
        FutureTask<InterruptedException> departure = new FutureTask<>(() -> assertThrows(InterruptedException.class,
                () -> summaries.execute(MINOS, "a", null, System.nanoTime())));
        Thread request = Thread.ofVirtual().start(departure);
        engine.started.await();
        request.interrupt();
        departure.get();
        assertEquals(1, metrics.snapshot().admitted().getFirst().count());
        assertEquals(0, gate.active());
    }

    private Code refusal(Client client) {
        return assertThrows(GatewayFailure.class, () -> summaries.execute(client, "a", null, System.nanoTime())).code();
    }
}
