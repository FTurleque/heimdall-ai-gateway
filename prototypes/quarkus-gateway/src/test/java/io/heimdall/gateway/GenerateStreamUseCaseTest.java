package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.FragmentSink;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.StreamEnd;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Order of the refusals of a streamed generation, what reaches the sink and when the slot is given back (DLG-03 to
 * DLG-07). Messages and fragments are synthetic.
 */
@Timeout(10)
class GenerateStreamUseCaseTest {

    /** Engine that pushes its fragments, then ends as the test asks. */
    private static final class StreamingEngine implements GenerationPort {
        private final AdmissionGate gate;
        private List<String> fragments = List.of("Un ", "deux ", "trois.");
        private StreamEnd end = StreamEnd.COMPLETE;
        private Code failure;
        private boolean interrupted;
        private int calls;
        private int activeWhileStreaming;
        private GenerationRoute route;
        private GenerationRequest request;
        private Duration remaining;

        private StreamingEngine(AdmissionGate gate) {
            this.gate = gate;
        }

        @Override
        public Answer generate(GenerationRoute chosen, GenerationRequest received, Duration left, ModelLoading loading) {
            throw new AssertionError("a streamed generation asks for no whole answer");
        }

        @Override
        public StreamEnd stream(GenerationRoute chosen, GenerationRequest received, Duration left, ModelLoading loading, FragmentSink sink)
                throws InterruptedException {
            calls++;
            route = chosen;
            request = received;
            remaining = left;
            for (String fragment : fragments) {
                sink.accept(fragment);
                activeWhileStreaming = gate.active();
            }
            Thread.sleep(5);
            if (interrupted) {
                throw new InterruptedException();
            }
            if (failure != null) {
                throw new GatewayFailure(failure);
            }
            return end;
        }
    }

    private static final String INSTRUCTION = "Consigne synthétique.";
    private static final GenerationRoute FICHE = TestRoutes.base("local:7b", 8_192, 400);
    private static final GenerationRoute ETROIT = TestRoutes.base("local:7b", 1_000, 100);
    private static final Duration LONG_TOTAL = Duration.ofSeconds(60);
    /** Below the common total time of the admitter, 5 s. */
    private static final Duration SHORT_TOTAL = Duration.ofSeconds(2);
    private static final Client ARGOS = TestClients.client("argos", new ClientLimits(4, 3), GenerateUseCase.OPERATION);
    private static final OutputSchema SCHEMA = OutputSchema.of(Map.of("type", "object"));

    private final AdmissionGate gate = new AdmissionGate(1);
    private final StreamingEngine engine = new StreamingEngine(gate);
    private final List<String> received = new ArrayList<>();
    private final ClientPolicy policy = TestClients.policy(Map.of("jeton-argos-jeton-argos-jeton-argos", ARGOS));
    private final GenerationRoutes routes = new GenerationRoutes(Map.of("argos", Map.of("fiche", FICHE, "etroit", ETROIT,
            "longue", FICHE.withMaxTotal(LONG_TOTAL, LONG_TOTAL),
            "breve", FICHE.withMaxTotal(SHORT_TOTAL, LONG_TOTAL))));
    private final Admitter admitter = TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5));
    private final GenerateUseCase useCase = new GenerateUseCase(policy, routes, admitter, engine);

    @Test
    void DLG_04_S1_relaysTheFragmentsInOrderAndHoldsTheSlotUntilTheEnd() throws InterruptedException {
        GenerationRequest request = text("fiche");
        GenerateUseCase.Streamed streamed = useCase.stream(ARGOS, request, System.nanoTime(), received::add);
        assertEquals(List.of("Un ", "deux ", "trois."), received);
        assertEquals(1, engine.calls);
        assertSame(FICHE, engine.route);
        assertSame(request, engine.request);
        assertEquals(1, engine.activeWhileStreaming, "the slot is held while the fragments leave");
        assertEquals(0, gate.active());
        assertTrue(streamed.engine().toMillis() >= 4);
        assertTrue(streamed.queued().toMillis() < 50);
        assertTrue(engine.remaining.compareTo(Duration.ofSeconds(5)) < 0);
        assertFalse(engine.remaining.isNegative());
    }

    @Test
    void BRN_01_givesAStreamTheTimeOfItsUsage() throws InterruptedException {
        useCase.stream(ARGOS, text("longue"), System.nanoTime(), received::add);
        assertTrue(engine.remaining.compareTo(Duration.ofSeconds(5)) > 0, () -> "left " + engine.remaining);
        assertTrue(engine.remaining.compareTo(LONG_TOTAL) < 0, () -> "left " + engine.remaining);
    }

    @Test
    void BRN_01_S3_givesAStreamNoMoreThanTheShorterTimeOfItsUsage() throws InterruptedException {
        useCase.stream(ARGOS, text("breve"), System.nanoTime(), received::add);
        assertTrue(engine.remaining.compareTo(SHORT_TOTAL) <= 0, () -> "left " + engine.remaining);
        assertTrue(engine.remaining.isPositive(), () -> "left " + engine.remaining);
    }

    @Test
    void DLG_01_S1_streamsAConversationToo() throws InterruptedException {
        List<ChatMessage> turns = List.of(new ChatMessage(ChatMessage.USER, "Un"), new ChatMessage(ChatMessage.ASSISTANT, "Deux"),
                new ChatMessage(ChatMessage.USER, "Trois"));
        useCase.stream(ARGOS, new GenerationRequest("fiche", INSTRUCTION, null, turns, null), System.nanoTime(), received::add);
        assertEquals(turns, engine.request.messages());
        assertEquals(3, received.size());
    }

    @Test
    void DLG_04_S2_reportsATruncatedOutputAsABadResponseAfterItsFragments() {
        engine.end = StreamEnd.TRUNCATED;
        assertEquals(Code.BAD_RESPONSE, refusal(text("fiche")));
        assertEquals(3, received.size());
        assertEquals(1, engine.calls);
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_04_S3_DLG_07_S1_aFailureAfterAFragmentFreesTheSlotWithoutRetry() {
        for (Code failure : new Code[] {Code.UNAVAILABLE, Code.TIMEOUT, Code.BAD_RESPONSE}) {
            engine.failure = failure;
            engine.calls = 0;
            engine.fragments = List.of("Un ");
            assertEquals(failure, refusal(text("fiche")));
            assertEquals(1, engine.calls);
            assertEquals(0, gate.active());
        }
    }

    @Test
    void DLG_07_S2_aCancelledStreamFreesTheSlot() {
        engine.interrupted = true;
        assertThrows(InterruptedException.class, () -> useCase.stream(ARGOS, text("fiche"), System.nanoTime(), received::add));
        assertEquals(0, gate.active());
        assertEquals(0, gate.queued());
    }

    @Test
    void DLG_06_S1_refusesASchemaWithoutInferenceNorQuota() throws InterruptedException {
        assertEquals(Code.INVALID_INPUT, refusal(new GenerationRequest("fiche", INSTRUCTION, "Texte.", SCHEMA)));
        // A request too large for its context is still a stream with a schema.
        assertEquals(Code.INVALID_INPUT, refusal(new GenerationRequest("etroit", INSTRUCTION, "a".repeat(4_000), SCHEMA)));
        assertEquals(0, engine.calls);
        for (int i = 0; i < 3; i++) {
            useCase.stream(ARGOS, text("fiche"), System.nanoTime(), received::add);
        }
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(text("fiche")));
        assertEquals(3, engine.calls);
    }

    @Test
    void DLG_05_S1_refusesBeforeAnyFragmentWhatTheWholeGenerationRefuses() throws InterruptedException {
        assertEquals(Code.INVALID_INPUT, refusal(text("Fiche")));
        assertEquals(Code.FORBIDDEN, refusal(text("inconnu")));
        assertEquals(Code.FORBIDDEN, refusal(new GenerationRequest("inconnu", INSTRUCTION, "Texte.", SCHEMA)));
        assertEquals(Code.INVALID_INPUT, refusal(new GenerationRequest("fiche", null, "Texte.", null)));
        assertEquals(Code.INVALID_INPUT, refusal(new GenerationRequest("fiche", INSTRUCTION, "a".repeat(12_000), null)));
        assertEquals(Code.CONTEXT_LIMIT, refusal(new GenerationRequest("etroit", INSTRUCTION, "a".repeat(4_000), null)));
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.BUSY, refusal(text("fiche")));
        }
        long expired = System.nanoTime() - Duration.ofSeconds(6).toNanos();
        assertEquals(Code.TIMEOUT,
                assertThrows(GatewayFailure.class, () -> useCase.stream(ARGOS, text("fiche"), expired, received::add)).code());
        assertEquals(0, engine.calls);
        assertEquals(List.of(), received);
    }

    private static GenerationRequest text(String usage) {
        return new GenerationRequest(usage, INSTRUCTION, "Texte synthétique.", null);
    }

    private Code refusal(GenerationRequest request) {
        return assertThrows(GatewayFailure.class, () -> useCase.stream(ARGOS, request, System.nanoTime(), received::add)).code();
    }
}
