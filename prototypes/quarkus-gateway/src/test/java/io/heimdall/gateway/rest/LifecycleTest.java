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

/** Delays without effect (CFG-01) or that contradict each other (ENT-02) stop the service at start-up, and its stop ends the work in progress. */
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
        String message = refusal(delays(Duration.ofMillis(total), Duration.ofMillis(ceiling), Duration.ofMillis(body)));
        assertTrue(message.startsWith(key + " ") && message.contains(limit), message);
    }

    @ParameterizedTest
    @CsvSource({"0,1,1,heimdall.engine.refresh-period,PT0S", "-1,1,1,heimdall.engine.refresh-period,PT-0.001S",
        "1,0,1,heimdall.engine.load-timeout,PT0S", "1,-1,1,heimdall.engine.load-timeout,PT-0.001S",
        "1,1,0,heimdall.admission.max-wait,PT0S", "1,1,-1,heimdall.admission.max-wait,PT-0.001S"})
    void CFG_01_S1_S2_stopsTheStartOnADelayThatIsNotAboveZeroAndNamesItWithItsValue(long refresh, long load, long wait, String key, String value) {
        Duration second = Duration.ofSeconds(1);
        String message = refusal(delays(Duration.ofMillis(refresh), Duration.ofMillis(load), Duration.ofMillis(wait), second, second, second));
        assertEquals(key + " (" + value + ") must be above zero", message);
    }

    /** The server counts this delay in whole milliseconds: a shorter one would cut every body at once. */
    @ParameterizedTest
    @CsvSource({"0,PT0S", "-1,PT-0.000000001S", "1,PT0.000000001S", "999999,PT0.000999999S"})
    void CFG_01_S1_S2_stopsTheStartOnABodyDelayBelowOneMillisecondAndNamesItWithItsValue(long nanos, String value) {
        Duration second = Duration.ofSeconds(1);
        assertEquals("heimdall.admission.body-timeout (" + value + ") must be at least one millisecond",
                refusal(delays(second, second, Duration.ofNanos(nanos))));
    }

    @Test
    void CFG_01_S3_startsWithTheShortestDelays() throws InterruptedException {
        Duration least = Duration.ofMillis(1);
        CountDownLatch warmingUp = new CountDownLatch(1);
        ModelKeeper keeper = new ModelKeeper(new LocalEngine(true, loading -> warmingUp.countDown()), new AdmissionGate(1), PATIENCE, PATIENCE, () -> false);
        Lifecycle lifecycle = new Lifecycle();
        // The first three only have to be above zero: nothing rounds them.
        Duration nanosecond = Duration.ofNanos(1);
        lifecycle.start(null, keeper, null, null, null, null, null, delays(nanosecond, nanosecond, nanosecond, least, least, least), IDLE, READ);
        try {
            assertTrue(warmingUp.await(PATIENCE.toSeconds(), TimeUnit.SECONDS), "the keeper never started");
        } finally {
            lifecycle.stop(null);
        }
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
        }, new AdmissionGate(1), PATIENCE, PATIENCE, System::nanoTime);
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

    private static String refusal(GatewayConfig config) {
        return assertThrows(IllegalStateException.class,
                () -> new Lifecycle().start(null, null, null, null, null, null, null, config, IDLE, READ)).getMessage();
    }

    private static GatewayConfig delays(Duration total, Duration ceiling, Duration body) {
        return delays(PATIENCE, PATIENCE, PATIENCE, total, ceiling, body);
    }

    private static GatewayConfig delays(Duration refresh, Duration load, Duration wait, Duration total, Duration ceiling, Duration body) {
        GatewayConfig.Engine engine = Fakes.fake(GatewayConfig.Engine.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "refreshPeriod" -> refresh;
            case "loadTimeout" -> load;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        GatewayConfig.Admission admission = Fakes.fake(GatewayConfig.Admission.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "maxWait" -> wait;
            case "maxTotal" -> total;
            case "bodyTimeout" -> body;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        GatewayConfig.Generation generation = Fakes.fake(GatewayConfig.Generation.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "maxTotalCeiling" -> ceiling;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        return Fakes.fake(GatewayConfig.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "engine" -> engine;
            case "admission" -> admission;
            case "generation" -> generation;
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }
}
