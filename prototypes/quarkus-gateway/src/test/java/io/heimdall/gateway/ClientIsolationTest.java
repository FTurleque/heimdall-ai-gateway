package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.VectorPolicy;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Quota and queue of an application through both operations, on a quota clock the test moves. */
@Timeout(10)
class ClientIsolationTest {

    private static final Duration MAX_WAIT = Duration.ofMillis(20);
    private static final Duration MAX_TOTAL = Duration.ofSeconds(5);

    private static final class CountingEngine implements InferencePort, EmbeddingPort {
        private int calls;

        @Override
        public Answer summarize(String text, OutputSchema schema, Duration remaining, ModelLoading loading) {
            calls++;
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

        @Override
        public boolean holdsModel(Duration remaining) {
            return true;
        }

        @Override
        public EngineIdentity identity(Duration remaining) {
            return new EngineIdentity("ollama", "0.32.0", "sha256:" + "a".repeat(64));
        }

        @Override
        public List<List<Double>> embed(List<String> texts, Duration remaining) {
            calls++;
            return texts.stream().map(text -> List.of(0.6, 0.8)).toList();
        }
    }

    private final Client twice = TestClients.client("twice", new ClientLimits(1, 2));
    private final Client neighbour = TestClients.client("neighbour", new ClientLimits(1, 2));
    private final CountingEngine engine = new CountingEngine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private long now;
    private final Admitter admitter = new Admitter(gate, new ClientQuota(() -> now), new RequestMetrics(Instant.EPOCH), MAX_WAIT, MAX_TOTAL,
            TestClients.LOAD_TIMEOUT);
    private final SummarizeUseCase summaries = new SummarizeUseCase(TestClients.policy(Map.of()), admitter, engine);
    private final EmbedUseCase vectors = new EmbedUseCase(TestClients.policy(Map.of()), admitter,
            Optional.of(new EmbedUseCase.Engine(VectorPolicy.base("embed:latest", "0.32.0", Set.of()), engine)));

    @Test
    void T07_refusesTheExhaustedApplicationAndServesTheOther() throws InterruptedException {
        summarize(twice);
        summarize(twice);
        engine.calls = 0;
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(twice));
        assertEquals(0, gate.active() + gate.queued());
        summarize(neighbour);
        assertEquals(1, engine.calls);
    }

    @Test
    void VEC_09_S3_countsSummariesAndBatchesTogether() throws InterruptedException {
        summarize(twice);
        embed(twice);
        engine.calls = 0;
        assertEquals(Code.QUOTA_EXHAUSTED, assertThrows(GatewayFailure.class, () -> embed(twice)).code());
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(twice));
        assertEquals(0, engine.calls);
    }

    @Test
    void ISO_01_S2_servesTheApplicationAgainOnceTheHourIsOver() throws InterruptedException {
        summarize(twice);
        summarize(twice);
        now += Duration.ofHours(1).toNanos();
        summarize(twice);
    }

    @Test
    void ISO_01_S3_aFullQueueDoesNotUseTheQuota() throws InterruptedException {
        AdmissionGate.Place waiting;
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            waiting = gate.enter(twice);
            for (int i = 0; i < 3; i++) {
                assertEquals(Code.BUSY, refusal(twice));
            }
            assertEquals(1, gate.queued());
        }
        waiting.await(Duration.ZERO).close();
        summarize(twice);
        summarize(twice);
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(twice));
    }

    @Test
    void ISO_04_S1_anExhaustedQuotaIsToldBeforeAFullQueue() throws InterruptedException {
        summarize(twice);
        summarize(twice);
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            gate.enter(twice);
            assertEquals(Code.QUOTA_EXHAUSTED, refusal(twice));
            gate.enter(neighbour);
            assertEquals(Code.BUSY, refusal(neighbour));
        }
    }

    @Test
    void aWaitThatExpiresStaysCounted() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.BUSY, refusal(twice));
            assertEquals(Code.BUSY, refusal(twice));
        }
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(twice));
        assertEquals(0, engine.calls);
    }

    @Test
    void aCancelledRequestStaysCounted() {
        for (int i = 0; i < 2; i++) {
            Thread.currentThread().interrupt();
            assertThrows(InterruptedException.class, () -> summarize(twice));
        }
        assertEquals(0, gate.active() + gate.queued());
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(twice));
        assertEquals(0, engine.calls);
    }

    @Test
    void aRequestAlreadyOutOfTimeIsNotAdmitted() throws InterruptedException {
        long expired = System.nanoTime() - MAX_TOTAL.plusSeconds(1).toNanos();
        for (int i = 0; i < 3; i++) {
            assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> summaries.execute(twice, "texte", null, expired)).code());
        }
        summarize(twice);
        summarize(twice);
    }

    private void summarize(Client client) throws InterruptedException {
        summaries.execute(client, "texte", null, System.nanoTime());
    }

    private void embed(Client client) throws InterruptedException {
        vectors.execute(client, List.of("texte"), System.nanoTime());
    }

    private Code refusal(Client client) {
        return assertThrows(GatewayFailure.class, () -> summarize(client)).code();
    }
}
