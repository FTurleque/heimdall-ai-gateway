package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.Availability;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.InstructionMeter;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InstructionProbe;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Objects assembled from the shipped configuration: they share one slot, and one owner holds the instruction (PRS-04). */
@Timeout(20)
class GatewayFactoryTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final Client ARGOS = new Client("argos", Set.of(Operations.SUMMARY), new ClientLimits(4, 600));

    private final GatewayFactory factory = new GatewayFactory();

    @Test
    void PRS_04_stopsTheStartWithoutAnOwnerOfTheInstructionOrWithTwo() throws IOException {
        GatewayConfig none = config(Map.of("heimdall.engine.instruction", ""));
        assertTrue(assertThrows(IllegalStateException.class, () -> factory.modelProfile(none)).getMessage().contains("lacks an instruction"));
        GatewayConfig two = config(Map.of("heimdall.engine.profile-manifest", "src/test/resources/profiles/embedded.yaml",
                "heimdall.profiles.admitted-statuses", "experimental"));
        assertTrue(assertThrows(IllegalStateException.class, () -> factory.modelProfile(two)).getMessage().contains("sets an instruction"));
    }

    @Test
    void runsOneRequestAtATimeInTheSlotOfTheConfiguration() throws Exception {
        GatewayConfig config = config(Map.of("heimdall.admission.max-wait", "50MS"));
        AdmissionGate gate = factory.admissionGate(config);
        Instant before = Instant.now();
        RequestMetrics metrics = factory.requestMetrics();
        assertFalse(metrics.snapshot().since().isBefore(before));
        try (Admitter admitter = factory.admitter(config, gate, metrics)) {
            SummarizeUseCase summaries = factory.summarize(new ClientPolicy(List.of()), admitter, new LocalEngine());
            assertEquals(new Answer.Text("Résumé."), summaries.execute(ARGOS, "Texte.", null, System.nanoTime()).answer());
            assertEquals(1, metrics.snapshot().admitted().size());
            try (AdmissionGate.Permit taken = gate.acquire(ENOUGH)) {
                assertEquals(Code.BUSY, assertThrows(GatewayFailure.class,
                        () -> summaries.execute(ARGOS, "Texte.", null, System.nanoTime())).code());
            }
        }
    }

    /** The shipped period is far above the patience of this test: only the count of the instruction allows a second attempt. */
    @Test
    void warmsUpAgainAtOnceOnceTheInstructionIsCounted() throws Exception {
        GatewayConfig config = config(Map.of());
        ModelProfile profile = TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null);
        AtomicReference<Thread> warmingUp = new AtomicReference<>();
        // The count ends once the keeper waits for it, as with an engine: an earlier end leaves nothing to wait for.
        InstructionProbe probe = (counted, remaining) -> {
            while (warmingUp.get().getState() != Thread.State.WAITING) {
                Thread.sleep(1);
            }
            return 10;
        };
        try (InstructionMeter meter = new InstructionMeter(probe, new AdmissionGate(1), ENOUGH, ENOUGH, System::nanoTime)) {
            LocalEngine engine = new LocalEngine(true, loading -> {
                if (meter.tokens(profile).isEmpty()) {
                    warmingUp.set(Thread.currentThread());
                    meter.request(profile);
                    throw new GatewayFailure(Code.UNAVAILABLE);
                }
            });
            try (ModelKeeper keeper = factory.modelKeeper(config, new AdmissionGate(1), engine, meter, profile)) {
                keeper.start();
                long deadline = System.nanoTime() + ENOUGH.toNanos();
                while (!keeper.ready(ENOUGH)) {
                    assertTrue(System.nanoTime() < deadline, "never ready");
                    Thread.sleep(5);
                }
                assertEquals(2, engine.texts.size());
            }
        }
    }

    @Test
    void PRS_09_S3_S5_measuresAgainOnlyAfterTheRefreshPeriodOfTheConfiguration() throws Exception {
        assertEquals(1, failedMeasures("1H"));
        assertEquals(2, failedMeasures("1MS"));
    }

    /** Measures that an engine out of order receives for two requests more than a millisecond apart. */
    private int failedMeasures(String period) throws Exception {
        ModelProfile profile = TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null);
        AtomicInteger calls = new AtomicInteger();
        HttpServer engine = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        engine.createContext("/", exchange -> {
            calls.incrementAndGet();
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        engine.start();
        GatewayConfig config = config(Map.of("heimdall.engine.url", "http://127.0.0.1:" + engine.getAddress().getPort(),
                "heimdall.engine.refresh-period", period));
        try (InstructionMeter meter = factory.instructionMeter(config, new AdmissionGate(1), new ObjectMapper())) {
            meter.request(profile);
            assertFalse(meter.awaitCount(profile));
            Thread.sleep(5);
            meter.request(profile);
            assertFalse(meter.awaitCount(profile));
        } finally {
            engine.stop(0);
        }
        return calls.get();
    }

    /** Without a measure of the instruction in progress, a failure waits for the shipped period, far above the patience of this test. */
    @Test
    void waitsForTheNextPeriodWhenNoCountExplainsTheFailure() throws Exception {
        GatewayConfig config = config(Map.of());
        ModelProfile profile = TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null);
        CountDownLatch first = new CountDownLatch(1);
        CountDownLatch second = new CountDownLatch(2);
        LocalEngine failing = new LocalEngine(true, loading -> {
            first.countDown();
            second.countDown();
            throw new GatewayFailure(Code.UNAVAILABLE);
        });
        try (InstructionMeter meter = new InstructionMeter((counted, remaining) -> 10, new AdmissionGate(1), ENOUGH, ENOUGH, System::nanoTime);
                ModelKeeper keeper = factory.modelKeeper(config, new AdmissionGate(1), failing, meter, profile)) {
            keeper.start();
            assertTrue(first.await(ENOUGH.toSeconds(), TimeUnit.SECONDS), "never tried");
            assertFalse(second.await(300, TimeUnit.MILLISECONDS), "tried again at once");
            assertFalse(keeper.ready(ENOUGH));
        }
    }

    @Test
    void readsTheStateOfAnEngineOutOfReach() {
        Reception reception = new Reception(Operations.VECTORS);
        LocalEngine absent = new LocalEngine(false, loading -> { });
        try (ModelKeeper keeper = new ModelKeeper(absent, new AdmissionGate(1), ENOUGH, ENOUGH, () -> false)) {
            Availability availability = factory.availability(absent, keeper,
                    new EmbedUseCase(reception.clients, reception.admitter, Optional.empty()), new GenerationRoutes(Map.of()));
            assertEquals(new Availability.States(false, false, false), availability.states());
        }
    }

    @Test
    void readsTheRightsOfAGenerationFromThePolicy() {
        Reception reception = new Reception(Operations.SUMMARY);
        String token = Reception.AUTHORIZATION.substring("Bearer ".length());
        assertEquals(Code.FORBIDDEN, assertThrows(GatewayFailure.class, () -> factory.generate(reception.clients, new GenerationRoutes(Map.of()),
                reception.admitter, null).authorize(token)).code());
    }

    @Test
    void INJ_05_stopsTheStartOnATemplateWithoutTheTagsAndNamesItsKey() throws IOException {
        for (String template : List.of("{text}", "<texte>{text}</texte>", "<article></article>{text}<article></article>",
                "<article>{text} -> fin</article>", "<article>< {text}</article>")) {
            GatewayConfig config = config(Map.of("heimdall.engine.message-template", template));
            InstructionMeter instructions = factory.instructionMeter(config, factory.admissionGate(config), new ObjectMapper());
            String message = assertThrows(IllegalStateException.class,
                    () -> factory.ollama(config, factory.modelProfile(config), new ObjectMapper(), instructions)).getMessage();
            assertEquals("heimdall.engine.message-template: the template must hold {text} exactly once, between <article> and </article>,"
                    + " with no angle bracket left open before or after it", message);
        }
    }

    /** The message is built before the runtime is looked at: a runtime never described is refused with it. */
    @Test
    void givesTheAdapterTheTemplateOfTheConfiguration() throws IOException {
        GatewayConfig config = config(Map.of());
        InstructionMeter instructions = factory.instructionMeter(config, factory.admissionGate(config), new ObjectMapper());
        OllamaAdapter adapter = factory.ollama(config, factory.modelProfile(config), new ObjectMapper(), instructions);
        assertEquals(Code.UNAVAILABLE, assertThrows(GatewayFailure.class,
                () -> adapter.summarize("Texte.", null, Duration.ofSeconds(5), needed -> { })).code());
    }

    @Test
    void refusesAnEngineOutsideLoopback() throws IOException {
        GatewayConfig config = config(Map.of("heimdall.engine.url", "http://192.0.2.1:11434"));
        AdmissionGate gate = factory.admissionGate(config);
        assertThrows(IllegalStateException.class, () -> factory.ollama(config, factory.modelProfile(config), new ObjectMapper(),
                factory.instructionMeter(config, gate, new ObjectMapper())));
    }

    private static GatewayConfig config(Map<String, String> settings) throws IOException {
        return new SmallRyeConfigBuilder().addDefaultInterceptors().addDiscoveredConverters().withMapping(GatewayConfig.class)
                .withSources(new PropertiesConfigSource(Path.of("src/main/resources/application.properties").toUri().toURL(), 100),
                        new PropertiesConfigSource(settings, "operator", 200))
                .build().getConfigMapping(GatewayConfig.class);
    }
}
