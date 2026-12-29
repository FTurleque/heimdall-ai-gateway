package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.InputText;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.OutputSchema;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class SummarizeUseCaseTest {

    private static final class RecordingEngine implements InferencePort {
        private int calls;
        private Duration remaining;
        private Code failure;

        @Override
        public Answer summarize(String text, OutputSchema schema, Duration left, ModelLoading loading) throws InterruptedException {
            calls++;
            remaining = left;
            if (failure != null) {
                throw new GatewayFailure(failure);
            }
            Thread.sleep(5);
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

    private static final Client ARGOS = TestClients.client("argos", TestClients.COMMON, SummarizeUseCase.OPERATION);

    private final RecordingEngine engine = new RecordingEngine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private final ClientPolicy policy = TestClients.policy(Map.of("jeton-fictif-jeton-fictif-jeton-fictif", ARGOS));
    private final SummarizeUseCase useCase =
            new SummarizeUseCase(policy, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)), engine);

    @Test
    void returnsTheSummaryWithItsTimings() throws InterruptedException {
        SummarizeUseCase.Summary summary = useCase.execute(ARGOS, "texte", null, System.nanoTime());
        assertEquals(new Answer.Text("résumé"), summary.answer());
        assertTrue(summary.engine().toMillis() >= 4);
        assertTrue(summary.queued().toMillis() < 50);
        assertTrue(engine.remaining.compareTo(Duration.ofSeconds(5)) < 0);
        assertFalse(engine.remaining.isNegative());
        assertEquals(0, gate.active());
    }

    @Test
    void authorizesThroughThePolicy() {
        assertEquals("argos", useCase.authorize("jeton-fictif-jeton-fictif-jeton-fictif").client().alias());
        assertThrows(GatewayFailure.class, () -> useCase.authorize("other"));
    }

    @Test
    void refusesInvalidTextWithoutInference() throws InterruptedException {
        for (String text : new String[] {null, "", " \n", "a".repeat(InputText.MAX_LENGTH + 1)}) {
            assertEquals(Code.INVALID_INPUT, refusal(text, System.nanoTime()));
        }
        assertEquals(0, engine.calls);
        useCase.execute(ARGOS, "a".repeat(InputText.MAX_LENGTH), null, System.nanoTime());
        assertEquals(1, engine.calls);
    }

    @Test
    void countsTheLengthOfATextInCodePoints() throws InterruptedException {
        String emoji = Character.toString(0x1F600);
        assertEquals(Code.INVALID_INPUT, refusal(emoji.repeat(12_001), System.nanoTime()));
        assertEquals(0, engine.calls);
        useCase.execute(ARGOS, emoji.repeat(12_000), null, System.nanoTime());
        assertEquals(1, engine.calls);
    }

    @Test
    void takesAsBlankWhatTheContractPatternTakesAsBlank() throws InterruptedException {
        for (String blank : List.of("\u00A0", "\u2007", "\u202F", "\uFEFF", "\t\n\u000B\f\r ", " \u00A0\uFEFF\u3000")) {
            assertEquals(Code.INVALID_INPUT, refusal(blank, System.nanoTime()), blank);
        }
        assertEquals(0, engine.calls);
        // Not blank for the pattern, whatever other definitions of a space say.
        for (String text : List.of("\u001C", "\u0085", "\u200B", "a\u00A0")) {
            assertEquals(new Answer.Text("résumé"), useCase.execute(ARGOS, text, null, System.nanoTime()).answer(), text);
        }
    }

    @Test
    void refusesAnExpiredRequestWithoutInference() {
        assertEquals(Code.TIMEOUT, refusal("texte", System.nanoTime() - Duration.ofSeconds(6).toNanos()));
        assertEquals(0, engine.calls);
    }

    @Test
    void refusesWhenTheWaitExceedsItsBound() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.BUSY, refusal("texte", System.nanoTime()));
        }
        assertEquals(0, engine.calls);
    }

    @Test
    void failureFreesTheSlotWithoutRetry() {
        engine.failure = Code.UNAVAILABLE;
        assertEquals(Code.UNAVAILABLE, refusal("texte", System.nanoTime()));
        assertEquals(1, engine.calls);
        assertEquals(0, gate.active());
    }

    @Test
    void aWaitCutShortByTheTotalTimeIsATimeout() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.TIMEOUT, refusal("texte", System.nanoTime() - Duration.ofSeconds(5).minusMillis(20).toNanos()));
        }
        assertEquals(0, engine.calls);
        assertEquals(0, gate.queued());
    }

    private Code refusal(String text, long receivedAt) {
        return assertThrows(GatewayFailure.class, () -> useCase.execute(ARGOS, text, null, receivedAt)).code();
    }
}
