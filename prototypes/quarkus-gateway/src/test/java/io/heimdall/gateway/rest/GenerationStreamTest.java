package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.FragmentSink;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.Recognised;
import io.heimdall.gateway.domain.StreamEnd;
import io.heimdall.gateway.domain.TokenRank;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.sse.OutboundSseEvent;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.jaxrs.SseImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** End of a stream whose generation fails in a way the contract does not name. Every wait is bounded. */
@Timeout(10)
class GenerationStreamTest {

    private static final String MARKER = "BALISE-PANNE-31";
    private static final Duration PATIENCE = Duration.ofSeconds(5);

    /** Engine that pushes its fragments, then fails as the test asks. */
    private static final class FailingEngine implements GenerationPort {
        private final List<String> fragments;
        private final Throwable failure;

        private FailingEngine(List<String> fragments, Throwable failure) {
            this.fragments = fragments;
            this.failure = failure;
        }

        @Override
        public Answer generate(GenerationRoute route, GenerationRequest request, Duration remaining) {
            throw new AssertionError("a streamed generation asks for no whole answer");
        }

        @Override
        public StreamEnd stream(GenerationRoute route, GenerationRequest request, Duration remaining, FragmentSink sink) {
            fragments.forEach(sink::accept);
            if (failure instanceof Error error) {
                throw error;
            }
            throw (RuntimeException) failure;
        }
    }

    /** Keeps every formatted line. */
    private static final class RecordingLogger extends Logger {
        private static final long serialVersionUID = 1L;
        private final transient List<String> lines = new CopyOnWriteArrayList<>();

        private RecordingLogger() {
            super("test");
        }

        @Override
        public boolean isEnabled(Level level) {
            return true;
        }

        @Override
        protected void doLog(Level level, String loggerClassName, Object message, Object[] parameters, Throwable thrown) {
            lines.add(String.valueOf(message));
        }

        @Override
        protected void doLogf(Level level, String loggerClassName, String format, Object[] parameters, Throwable thrown) {
            lines.add(String.format(format, parameters));
        }
    }

    private static final Client ARGOS = new Client("argos", Set.of(GenerateUseCase.OPERATION), new ClientLimits(4, 600));

    private final AdmissionGate gate = new AdmissionGate(1);
    private final RecordingLogger log = new RecordingLogger();
    private final UUID id = UUID.randomUUID();

    @Test
    void DLG_04_endsAnOpenStreamWithOneErrorWhenTheGenerationFailsUnexpectedly() throws InterruptedException {
        List<OutboundSseEvent> events = stream(List.of("Un ", "deux"), new IllegalStateException(MARKER)).open()
                .collect().asList().await().atMost(PATIENCE);

        assertEquals(List.of("fragment", "fragment", "error"), events.stream().map(OutboundSseEvent::getName).toList());
        assertEquals(Map.of("requestId", id, "code", Code.UNAVAILABLE), events.getLast().getData());
        // The class of the failure, then the outcome of the request: never the message of the exception.
        assertEquals(2, log.lines.size(), log.lines.toString());
        assertEquals("generation stream failed: java.lang.IllegalStateException", log.lines.getFirst());
        assertTrue(log.lines.getLast().matches(
                "generation client=argos token=current usage=fiche outcome=UNAVAILABLE first_fragment_ms=\\d+ total_ms=\\d+ fragments=2"), log.lines.toString());
        assertFalse(log.lines.toString().contains(MARKER));
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_05_reportsAnUnexpectedFailureBeforeAnyFragmentToTheRequestThread() {
        IllegalStateException failure = new IllegalStateException(MARKER);
        assertEquals(failure, assertThrows(IllegalStateException.class, () -> stream(List.of(), failure).open()));
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_05_neverLeavesTheRequestThreadWaitingForAGenerationThatDied() {
        // An error is no exception the generation handles: the request thread must still get an end.
        assertThrows(IllegalStateException.class, () -> stream(List.of(), new StackOverflowError()).open());
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_04_closesAnOpenStreamWhoseGenerationDied() throws InterruptedException {
        List<OutboundSseEvent> events = stream(List.of("Un "), new StackOverflowError()).open().collect().asList().await().atMost(PATIENCE);
        // No final event: the client reads the output as incomplete.
        assertEquals(List.of("fragment"), events.stream().map(OutboundSseEvent::getName).toList());
        assertEquals(0, gate.active());
    }

    private GenerationStream stream(List<String> fragments, Throwable failure) {
        Admitter admitter = new Admitter(gate, new ClientQuota(System::nanoTime), Duration.ofMillis(50), Duration.ofSeconds(5));
        GenerateUseCase useCase = new GenerateUseCase(new ClientPolicy(List.of(new DeclaredToken("argos", "token-a", ARGOS, TokenRank.CURRENT))),
                new GenerationRoutes(Map.of("argos", Map.of("fiche", GenerationRoute.base("local:7b", 8_192, 400)))), admitter,
                new FailingEngine(fragments, failure));
        GenerationRequest input = new GenerationRequest("fiche", "Consigne synthétique.", "Texte synthétique.", null);
        RequestIntake.Accepted request = new RequestIntake.Accepted(id, new Recognised(ARGOS, TokenRank.CURRENT), System.nanoTime());
        return new GenerationStream(useCase, request, input, routing(), SseImpl.INSTANCE, log,
                () -> "usage=fiche");
    }

    /** A request that no client leaves: it only takes handlers. */
    private static RoutingContext routing() {
        return (RoutingContext) Proxy.newProxyInstance(RoutingContext.class.getClassLoader(), new Class<?>[] {RoutingContext.class},
                (proxy, method, arguments) -> {
                    if ("addEndHandler".equals(method.getName())) {
                        return 0;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
