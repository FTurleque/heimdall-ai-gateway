package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.TestLoads;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.application.InstructionMeter;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.PromptStrategy;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Delays that contradict each other stop the service at start-up (ENT-02), and its stop ends the work in progress. */
@Timeout(20)
class LifecycleTest {

    private static final Duration IDLE = Duration.ofMinutes(5);
    private static final Duration READ = Duration.ofSeconds(15);
    private static final Duration PATIENCE = Duration.ofSeconds(5);
    private static final String TOTAL = "heimdall.admission.max-total";
    private static final String IDLE_NAME = "quarkus.http.idle-timeout";

    @Test
    void acceptsATotalTimeJustBelowTheIdleDelay() {
        assertDoesNotThrow(() -> Lifecycle.requireBelow(TOTAL, IDLE.minusMillis(1), IDLE_NAME, IDLE));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    void ENT_02_S3_refusesATotalTimeThatReachesTheIdleDelay(long excess) {
        IllegalStateException refusal = assertThrows(IllegalStateException.class,
                () -> Lifecycle.requireBelow(TOTAL, IDLE.plusMillis(excess), IDLE_NAME, IDLE));
        assertTrue(refusal.getMessage().contains(TOTAL), refusal.getMessage());
        assertTrue(refusal.getMessage().contains(IDLE_NAME), refusal.getMessage());
    }

    @ParameterizedTest
    @CsvSource({"300000,1000,1000,heimdall.admission.max-total,quarkus.http.idle-timeout",
        "1000,300000,1000,heimdall.generation.max-total-ceiling,quarkus.http.idle-timeout",
        "1000,1000,15000,heimdall.admission.body-timeout,quarkus.http.read-timeout"})
    void ENT_02_S3_stopsTheStartOnEachDelayThatReachesTheOneOfTheServer(long total, long ceiling, long body, String key, String limit) {
        GatewayConfig config = delays(Duration.ofMillis(total), Duration.ofMillis(ceiling), Duration.ofMillis(body));
        IllegalStateException refusal = assertThrows(IllegalStateException.class,
                () -> new Lifecycle().start(null, null, null, null, null, null, null, config, IDLE, READ));
        assertTrue(refusal.getMessage().startsWith(key + " ") && refusal.getMessage().contains(limit), refusal.getMessage());
    }

    @Test
    void stopsAServiceThatNeverStarted() {
        assertDoesNotThrow(() -> new Lifecycle().stop(null));
    }

    /** A warm-up, a measure of an instruction and a load of a request, none of which ends by itself. */
    @Test
    void interruptsTheWorkInProgressWhenTheServiceStops() throws Exception {
        CountDownLatch started = new CountDownLatch(3);
        CountDownLatch interrupted = new CountDownLatch(3);
        TestLoads.Work endless = () -> {
            started.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException stopped) {
                interrupted.countDown();
                throw stopped;
            }
        };
        ModelKeeper keeper = new ModelKeeper(new LocalEngine(true, loading -> endless.run()), new AdmissionGate(1), PATIENCE, PATIENCE, () -> false);
        InstructionMeter meter = new InstructionMeter((profile, remaining) -> {
            endless.run();
            return 1;
        }, new AdmissionGate(1), PATIENCE);
        Reception reception = new Reception(Operations.SUMMARY);
        SummarizeUseCase summaries = new SummarizeUseCase(reception.clients, reception.admitter,
                new LocalEngine(true, loading -> loading.await(TestLoads.running(endless))));
        Lifecycle lifecycle = new Lifecycle();
        lifecycle.start(null, keeper, summaries, null, null, meter, reception.admitter,
                delays(IDLE.minusMillis(1), IDLE.minusMillis(1), READ.minusMillis(1)), IDLE, READ);
        meter.request(TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null));
        Client client = new Client("argos", Set.of(Operations.SUMMARY), new ClientLimits(4, 600));
        FutureTask<GatewayFailure> refusal = new FutureTask<>(() -> assertThrows(GatewayFailure.class,
                () -> summaries.execute(client, "Texte.", null, System.nanoTime())));
        Thread.ofVirtual().start(refusal);
        assertTrue(started.await(PATIENCE.toSeconds(), TimeUnit.SECONDS), "the work never started");
        assertEquals(3, interrupted.getCount());

        lifecycle.stop(null);

        assertTrue(interrupted.await(PATIENCE.toSeconds(), TimeUnit.SECONDS), interrupted.getCount() + " still running");
        assertEquals(Code.UNAVAILABLE, refusal.get(PATIENCE.toSeconds(), TimeUnit.SECONDS).code());
    }

    private static GatewayConfig delays(Duration total, Duration ceiling, Duration body) {
        GatewayConfig.Admission admission = Fakes.fake(GatewayConfig.Admission.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "maxTotal" -> total;
            case "bodyTimeout" -> body;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        GatewayConfig.Generation generation = Fakes.fake(GatewayConfig.Generation.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "maxTotalCeiling" -> ceiling;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        return Fakes.fake(GatewayConfig.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "admission" -> admission;
            case "generation" -> generation;
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }
}
