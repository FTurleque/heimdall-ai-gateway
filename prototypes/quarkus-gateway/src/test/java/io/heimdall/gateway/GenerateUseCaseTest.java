package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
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
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.StreamEnd;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Order of the refusals of a generation and what reaches the engine (GNR-01, GNR-03 to GNR-06, GNR-08, GNR-09). */
@Timeout(10)
class GenerateUseCaseTest {

    private static final class RecordingEngine implements GenerationPort {
        private int calls;
        private GenerationRoute route;
        private GenerationRequest request;
        private Duration remaining;
        private Code failure;

        @Override
        public Answer generate(GenerationRoute chosen, GenerationRequest received, Duration left, ModelLoading loading) throws InterruptedException {
            calls++;
            route = chosen;
            request = received;
            remaining = left;
            if (failure != null) {
                throw new GatewayFailure(failure);
            }
            Thread.sleep(5);
            return new Answer.Text("sortie");
        }

        @Override
        public StreamEnd stream(GenerationRoute chosen, GenerationRequest received, Duration left, ModelLoading loading, FragmentSink sink) {
            throw new AssertionError("a whole generation asks for no stream");
        }
    }

    private static final String INSTRUCTION = "Consigne synthétique.";
    private static final GenerationRoute FICHE = TestRoutes.base("local:7b", 8_192, 400);
    private static final GenerationRoute ANALYSE = TestRoutes.base("autre:1b", 4_096, 128);
    private static final GenerationRoute INTEGRE = TestRoutes.embedded("essai-embedded:0.1.0", 4_096, 256);
    private static final Duration LONG_TOTAL = Duration.ofSeconds(60);
    private static final GenerationRoute LONGUE = FICHE.withMaxTotal(LONG_TOTAL, LONG_TOTAL);
    /** Below the wait of the queue. */
    private static final GenerationRoute BREVE = FICHE.withMaxTotal(Duration.ofMillis(10), LONG_TOTAL);
    private static final Client ARGOS =
            TestClients.client("argos", new ClientLimits(4, 3), GenerateUseCase.OPERATION, SummarizeUseCase.OPERATION);
    private static final Client JARVIS = TestClients.client("jarvis", TestClients.COMMON, GenerateUseCase.OPERATION);
    private static final Client MINOS = TestClients.client("minos", TestClients.COMMON, "vectors");

    private final RecordingEngine engine = new RecordingEngine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private final ClientPolicy policy = TestClients.policy(Map.of("jeton-argos-jeton-argos-jeton-argos", ARGOS,
            "jeton-jarvis-jeton-jarvis-jeton-jarvis", JARVIS, "jeton-minos-jeton-minos-jeton-minos", MINOS));
    private final GenerationRoutes routes = new GenerationRoutes(Map.of("argos", Map.of("fiche", FICHE, "analyse", ANALYSE,
            "longue", LONGUE, "breve", BREVE),
            "jarvis", Map.of("fiche", INTEGRE, "approfondir", INTEGRE)));
    private final Admitter admitter = TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5));
    private final GenerateUseCase useCase = new GenerateUseCase(policy, routes, admitter, engine);

    @Test
    void GNR_01_S1_returnsTheAnswerWithItsTimingsAfterOneCall() throws InterruptedException {
        GenerationRequest request = request("fiche", INSTRUCTION, "Texte synthétique.");
        GenerateUseCase.Generation generation = useCase.execute(ARGOS, request, System.nanoTime());
        assertEquals(new Answer.Text("sortie"), generation.answer());
        assertEquals(1, engine.calls);
        assertSame(request, engine.request);
        assertTrue(generation.engine().toMillis() >= 4);
        assertTrue(generation.queued().toMillis() < 50);
        assertTrue(engine.remaining.compareTo(Duration.ofSeconds(5)) < 0);
        assertFalse(engine.remaining.isNegative());
        assertEquals(0, gate.active());
    }

    @Test
    void GNR_04_S1_authorizesTheRightToGenerateOnly() {
        assertEquals("argos", useCase.authorize("jeton-argos-jeton-argos-jeton-argos").client().alias());
        assertEquals(Code.UNAUTHENTICATED, assertThrows(GatewayFailure.class, () -> useCase.authorize("other")).code());
        assertEquals(Code.FORBIDDEN, assertThrows(GatewayFailure.class, () -> useCase.authorize("jeton-minos-jeton-minos-jeton-minos")).code());
    }

    @Test
    void GNR_03_S2_S3_callsTheRouteOfTheApplicationAndOfTheUsage() throws InterruptedException {
        useCase.execute(ARGOS, request("fiche", INSTRUCTION, "Texte."), System.nanoTime());
        assertSame(FICHE, engine.route);
        useCase.execute(ARGOS, request("analyse", INSTRUCTION, "Texte."), System.nanoTime());
        assertSame(ANALYSE, engine.route);
        useCase.execute(JARVIS, request("fiche", null, "Texte."), System.nanoTime());
        assertSame(INTEGRE, engine.route);
    }

    @Test
    void PID_05_givesTheProfileOfAUsageTheApplicationDeclaresOnly() {
        ModelProfile profile = TestProfiles.embedded("essai", "essai:0.1.0", 4_096, 256);
        GenerationRoutes published = new GenerationRoutes(Map.of("argos",
                Map.of("publie", GenerationRoute.of(profile, Duration.ofSeconds(5), 4_000), "fiche", FICHE)));
        GenerateUseCase served = new GenerateUseCase(policy, published, admitter, engine);
        assertEquals(Optional.of(profile), served.profile(ARGOS, "publie"));
        assertEquals(Optional.empty(), served.profile(ARGOS, "fiche"), "a base model has no profile");
        assertEquals(Optional.empty(), served.profile(JARVIS, "publie"));
        assertEquals(Optional.empty(), served.profile(ARGOS, "inconnu"));
    }

    @Test
    void GNR_03_S4_refusesAMissingOrMalformedUsageWithoutInference() {
        for (String usage : new String[] {null, "", "Fiche", "fiche-", "a".repeat(65)}) {
            assertEquals(Code.INVALID_INPUT, refusal(ARGOS, request(usage, INSTRUCTION, "Texte.")), usage);
        }
        assertEquals(0, engine.calls);
    }

    @Test
    void GNR_04_S2_refusesAlikeAUsageOfAnotherApplicationAndAnUnknownOne() {
        assertTrue(useCase.declares(ARGOS, "fiche"));
        assertFalse(useCase.declares(ARGOS, "approfondir"));
        assertEquals(Code.FORBIDDEN, refusal(ARGOS, request("approfondir", INSTRUCTION, "Texte.")));
        assertEquals(Code.FORBIDDEN, refusal(ARGOS, request("inconnu", INSTRUCTION, "Texte.")));
        assertEquals(0, engine.calls);
        assertEquals(0, gate.active() + gate.queued());
    }

    @Test
    void anUndeclaredUsageIsRefusedBeforeItsContentIsJudged() {
        assertEquals(Code.FORBIDDEN, refusal(ARGOS, request("inconnu", null, " ")));
    }

    @Test
    void GNR_05_refusesAnInstructionThatContradictsTheRouteWithoutInference() {
        assertEquals(Code.INVALID_INPUT, refusal(ARGOS, request("fiche", null, "Texte.")));
        assertEquals(Code.INVALID_INPUT, refusal(JARVIS, request("approfondir", INSTRUCTION, "Texte.")));
        assertEquals(0, engine.calls);
    }

    @Test
    void GNR_06_S1_refusesARequestAboveTheContextWithoutInferenceNorQuota() throws InterruptedException {
        assertEquals(Code.CONTEXT_LIMIT, refusal(ARGOS, request("analyse", INSTRUCTION, "a".repeat(4_000))));
        assertEquals(Code.INVALID_INPUT, refusal(ARGOS, request("fiche", INSTRUCTION, "a".repeat(12_000))));
        assertEquals(0, engine.calls);
        // The quota of three requests is untouched by the refusals above.
        for (int i = 0; i < 3; i++) {
            useCase.execute(ARGOS, request("fiche", INSTRUCTION, "Texte."), System.nanoTime());
        }
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(ARGOS, request("fiche", INSTRUCTION, "Texte.")));
        assertEquals(3, engine.calls);
    }

    @Test
    void GNR_08_S1_refusesWhenTheWaitExceedsItsBound() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.BUSY, refusal(ARGOS, request("fiche", INSTRUCTION, "Texte.")));
        }
        assertEquals(0, engine.calls);
    }

    @Test
    void GNR_08_S2_sharesTheQuotaOfTheApplicationWithItsSummaries() throws InterruptedException {
        SummarizeUseCase summaries = new SummarizeUseCase(policy, admitter, new AnsweringEngine());
        for (int i = 0; i < 3; i++) {
            summaries.execute(ARGOS, "texte", null, System.nanoTime());
        }
        assertEquals(Code.QUOTA_EXHAUSTED, refusal(ARGOS, request("fiche", INSTRUCTION, "Texte.")));
        assertEquals(0, engine.calls);
    }

    @Test
    void GNR_09_aFailureFreesTheSlotWithoutRetry() {
        for (Code failure : new Code[] {Code.UNAVAILABLE, Code.TIMEOUT, Code.BAD_RESPONSE}) {
            engine.failure = failure;
            engine.calls = 0;
            assertEquals(failure, refusal(JARVIS, request("approfondir", null, "Texte.")));
            assertEquals(1, engine.calls);
            assertEquals(0, gate.active());
        }
    }

    @Test
    void refusesAnExpiredRequestWithoutInference() {
        GenerationRequest request = request("fiche", INSTRUCTION, "Texte.");
        long expired = System.nanoTime() - Duration.ofSeconds(6).toNanos();
        assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> useCase.execute(ARGOS, request, expired)).code());
        assertEquals(0, engine.calls);
    }

    @Test
    void BRN_01_givesTheEngineTheTimeOfTheUsageAndNoMoreThanTheCommonOneToTheOthers() throws InterruptedException {
        Duration common = Duration.ofSeconds(5);
        useCase.execute(ARGOS, request("longue", INSTRUCTION, "Texte."), System.nanoTime());
        assertTrue(engine.remaining.compareTo(common) > 0, () -> "left " + engine.remaining);
        assertTrue(engine.remaining.compareTo(LONG_TOTAL) < 0, () -> "left " + engine.remaining);
        useCase.execute(ARGOS, request("fiche", INSTRUCTION, "Texte."), System.nanoTime());
        assertTrue(engine.remaining.compareTo(common) < 0, () -> "left " + engine.remaining);
    }

    @Test
    void BRN_01_S1_servesAnAgeOnlyAUsageWithALongTotalTimeAllows() throws InterruptedException {
        long received = System.nanoTime() - Duration.ofSeconds(6).toNanos();
        useCase.execute(ARGOS, request("longue", INSTRUCTION, "Texte."), received);
        assertEquals(1, engine.calls);
        GenerationRequest common = request("fiche", INSTRUCTION, "Texte.");
        assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> useCase.execute(ARGOS, common, received)).code());
        assertEquals(1, engine.calls);
    }

    @Test
    void BRN_01_boundsTheWaitOfAUsageByItsTotalTimeWhenItEndsFirst() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.TIMEOUT, refusal(ARGOS, request("breve", INSTRUCTION, "Texte.")));
            // A long total time gives no longer wait: the common bound of the queue answers.
            assertEquals(Code.BUSY, refusal(ARGOS, request("longue", INSTRUCTION, "Texte.")));
        }
        assertEquals(0, engine.calls);
        assertEquals(0, gate.active() + gate.queued());
    }

    private static GenerationRequest request(String usage, String instruction, String text) {
        return new GenerationRequest(usage, instruction, text, null);
    }

    private Code refusal(Client client, GenerationRequest request) {
        return assertThrows(GatewayFailure.class, () -> useCase.execute(client, request, System.nanoTime())).code();
    }
}
