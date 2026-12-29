package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InputText;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.VectorPolicy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class EmbedUseCaseTest {

    private static final String DIGEST_A = "sha256:" + "a".repeat(64);
    private static final String DIGEST_B = "sha256:" + "b".repeat(64);
    /** Texts at least this long overflow the context of the fake engine. */
    private static final int LIMIT = 10;

    private static final Client MINOS = TestClients.client("minos", TestClients.COMMON, Operations.VECTORS);

    private static class ScriptedEngine implements EmbeddingPort {
        private final List<String> journal = new ArrayList<>();
        private final List<EngineIdentity> identities = new ArrayList<>(List.of(engineIdentity("0.32.0", DIGEST_A)));
        private int identityReads;
        private Code embedFailure;
        private boolean batchDropsOne;
        private boolean overflowOnlyInBatch;
        private int limit = LIMIT;
        private ModelLoad load = TestLoads.IN_MEMORY;

        @Override
        public boolean holdsModel(Duration remaining) {
            return true;
        }

        @Override
        public EngineIdentity identity(Duration remaining) {
            journal.add("identity");
            return identities.get(Math.min(identityReads++, identities.size() - 1));
        }

        @Override
        public ModelLoad modelLoad() {
            return load;
        }

        @Override
        public List<List<Double>> embed(List<String> texts, Duration remaining) throws InterruptedException {
            journal.add("embed" + texts.size());
            if (embedFailure != null) {
                throw new GatewayFailure(embedFailure);
            }
            boolean overflow = texts.stream().anyMatch(text -> text.length() >= limit);
            if (overflow && !(overflowOnlyInBatch && texts.size() == 1)) {
                throw new GatewayFailure(Code.CONTEXT_LIMIT);
            }
            Thread.sleep(2);
            List<List<Double>> vectors = new ArrayList<>(texts.stream().<List<Double>>map(text -> List.of(0.6, 0.8)).toList());
            if (batchDropsOne && texts.size() > 1) {
                vectors.remove(0);
            }
            return vectors;
        }
    }

    private static EngineIdentity engineIdentity(String version, String digest) {
        return new EngineIdentity("ollama", version, digest);
    }

    private final ScriptedEngine engine = new ScriptedEngine();
    private final AdmissionGate gate = new AdmissionGate(1);
    private final ClientPolicy clients = TestClients.policy(Map.of("jeton-fictif-jeton-fictif-jeton-fictif", MINOS));
    private final VectorPolicy policy = VectorPolicy.base("embed:latest", "0.32.0", Set.of("0.40.21"));
    private final EmbedUseCase useCase = new EmbedUseCase(clients, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                Optional.of(new EmbedUseCase.Engine(policy, engine)));

    private Code refusal(List<String> texts) {
        return assertThrows(GatewayFailure.class, () -> useCase.execute(MINOS, texts, System.nanoTime())).code();
    }

    @Test
    void returnsOneVectorPerTextInOrderWithTheSignatureReadBeforeAndAfter() throws InterruptedException {
        EmbedUseCase.Embedding embedding = useCase.execute(MINOS, List.of("a", "b", "a"), System.nanoTime());
        assertEquals(3, embedding.vectors().size());
        assertEquals(2, embedding.signature().dimension());
        assertEquals(DIGEST_A, embedding.signature().model());
        assertEquals("ollama/0.32.0", embedding.signature().engine());
        assertEquals(List.of("identity", "embed3", "identity"), engine.journal);
        assertTrue(embedding.engine().toMillis() >= 1);
        assertEquals(0, gate.active());
    }

    @Test
    void authorizesThroughThePolicyForTheVectorOperationOnly() {
        assertEquals("minos", useCase.authorize("jeton-fictif-jeton-fictif-jeton-fictif").client().alias());
        assertEquals(Code.UNAUTHENTICATED, assertThrows(GatewayFailure.class, () -> useCase.authorize("other")).code());
        ClientPolicy summaryOnly = TestClients.policy(Map.of("jeton-fictif-jeton-fictif-jeton-fictif", TestClients.client("argos", TestClients.COMMON, Operations.SUMMARY)));
        EmbedUseCase other = new EmbedUseCase(summaryOnly, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                Optional.empty());
        assertEquals(Code.FORBIDDEN, assertThrows(GatewayFailure.class, () -> other.authorize("jeton-fictif-jeton-fictif-jeton-fictif")).code());
    }

    @Test
    void refusesAnInvalidBatchWithoutCallingTheEngine() {
        List<List<String>> invalid = new ArrayList<>(List.of(Collections.emptyList(), List.of(""), List.of(" \n"), List.of("a", " "),
                Collections.nCopies(EmbedUseCase.MAX_TEXTS + 1, "a"), List.of("a".repeat(InputText.MAX_LENGTH + 1))));
        invalid.add(java.util.Arrays.asList("a", null));
        for (List<String> texts : invalid) {
            assertEquals(Code.INVALID_INPUT, refusal(texts));
        }
        assertEquals(Code.INVALID_INPUT, assertThrows(GatewayFailure.class, () -> useCase.execute(MINOS, null, System.nanoTime())).code());
        assertEquals(List.of(), engine.journal);
    }

    @Test
    void countsTheLengthOfATextInCodePoints() throws InterruptedException {
        engine.limit = Integer.MAX_VALUE;
        String emoji = new String(Character.toChars(0x1F600));
        // 7 000 code points are 14 000 UTF-16 units: the contract bounds code points.
        assertEquals(1, useCase.execute(MINOS, List.of(emoji.repeat(7_000)), System.nanoTime()).vectors().size());
        assertEquals(1, useCase.execute(MINOS, List.of(emoji.repeat(InputText.MAX_LENGTH)), System.nanoTime()).vectors().size());
        assertEquals(Code.INVALID_INPUT, refusal(List.of(emoji.repeat(InputText.MAX_LENGTH + 1))));
    }

    @Test
    void takesAsBlankWhatTheContractPatternTakesAsBlank() throws InterruptedException {
        for (String blank : List.of("\u00A0", "\u1680", "\u2000", "\u2003", "\u200A", "\u2028", "\u2029", "\u202F", "\u205F", "\u3000",
                "\uFEFF", "\t\n\u000B\f\r ", " \u00A0\uFEFF\u3000")) {
            assertEquals(Code.INVALID_INPUT, refusal(List.of("a", blank)), blank);
        }
        engine.journal.clear();
        // Not blank for the pattern, whatever other definitions of a space say.
        for (String text : List.of("\u200B", "\u0085", "\u001C", "a\u00A0", "\u180E")) {
            assertEquals(1, useCase.execute(MINOS, List.of(text), System.nanoTime()).vectors().size(), text);
        }
    }

    @Test
    void acceptsTheLargestBatch() throws InterruptedException {
        EmbedUseCase.Embedding embedding = useCase.execute(MINOS, Collections.nCopies(EmbedUseCase.MAX_TEXTS, "a"), System.nanoTime());
        assertEquals(EmbedUseCase.MAX_TEXTS, embedding.vectors().size());
    }

    @Test
    void refusesWithoutAPolicyAndWithoutCallingTheEngine() {
        EmbedUseCase unconfigured = new EmbedUseCase(clients, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                Optional.empty());
        assertEquals(Code.UNAVAILABLE, assertThrows(GatewayFailure.class,
                () -> unconfigured.execute(MINOS, List.of("a"), System.nanoTime())).code());
        assertEquals(List.of(), engine.journal);
    }

    @Test
    void computesNothingWhenTheModelDoesNotLoad() {
        engine.load = TestLoads.running(() -> {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        });
        assertEquals(Code.BAD_RESPONSE, refusal(List.of("a")));
        assertEquals(List.of("identity"), engine.journal);
    }

    @Test
    void refusesAnIncompleteResultWholeAndWithoutRetry() {
        engine.batchDropsOne = true;
        assertEquals(Code.BAD_RESPONSE, refusal(List.of("a", "b")));
        assertEquals(List.of("identity", "embed2", "identity"), engine.journal);
        assertEquals(0, gate.active());
    }

    @Test
    void locatesTheFirstTextThatOverflowsByAskingOneByOneInOrder() {
        GatewayFailure failure = assertThrows(GatewayFailure.class,
                () -> useCase.execute(MINOS, List.of("a", "b".repeat(LIMIT), "c".repeat(LIMIT)), System.nanoTime()));
        assertEquals(Code.CONTEXT_LIMIT, failure.code());
        assertEquals(OptionalInt.of(1), failure.textIndex());
        assertEquals(List.of("identity", "embed3", "embed1", "embed1"), engine.journal);
        assertEquals(0, gate.active());
    }

    @Test
    void locatesAnOverflowOfTheFirstText() {
        GatewayFailure failure = assertThrows(GatewayFailure.class,
                () -> useCase.execute(MINOS, List.of("b".repeat(LIMIT), "a"), System.nanoTime()));
        assertEquals(OptionalInt.of(0), failure.textIndex());
    }

    @Test
    void VEC_06_S1_aDeadlineThatExpiresWhileLocatingTheTextIsATimeoutWithoutPosition() throws InterruptedException {
        ScriptedEngine slow = new ScriptedEngine() {
            @Override
            public List<List<Double>> embed(List<String> texts, Duration remaining) throws InterruptedException {
                if (texts.size() == 1) {
                    Thread.sleep(70);
                }
                return super.embed(texts, remaining);
            }
        };
        EmbedUseCase search = new EmbedUseCase(clients, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofMillis(200)),
                Optional.of(new EmbedUseCase.Engine(policy, slow)));
        GatewayFailure failure = assertThrows(GatewayFailure.class,
                () -> search.execute(MINOS, List.of("a", "b", "c", "d", "e", "f".repeat(LIMIT)), System.nanoTime()));
        assertEquals(Code.TIMEOUT, failure.code());
        assertFalse(failure.textIndex().isPresent());
        // The search stopped early: it did not ask the last texts.
        assertTrue(slow.journal.size() < 2 + 1 + 6, slow.journal.toString());
        assertEquals(0, gate.active() + gate.queued());
        assertEquals(1, search.execute(MINOS, List.of("a"), System.nanoTime()).vectors().size());
    }

    @Test
    void failsWhenTheBatchOverflowsButNoTextDoesAlone() {
        engine.overflowOnlyInBatch = true;
        assertEquals(Code.BAD_RESPONSE, refusal(List.of("a".repeat(LIMIT), "b")));
    }

    @Test
    void carriesAnotherFailureOfTheSearchWithoutPosition() {
        ScriptedEngine failing = new ScriptedEngine() {
            @Override
            public List<List<Double>> embed(List<String> texts, Duration remaining) throws InterruptedException {
                if (texts.size() == 1) {
                    throw new GatewayFailure(Code.UNAVAILABLE);
                }
                return super.embed(texts, remaining);
            }
        };
        EmbedUseCase search = new EmbedUseCase(clients, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                Optional.of(new EmbedUseCase.Engine(policy, failing)));
        GatewayFailure failure = assertThrows(GatewayFailure.class,
                () -> search.execute(MINOS, List.of("a", "b".repeat(LIMIT)), System.nanoTime()));
        assertEquals(Code.UNAVAILABLE, failure.code());
        assertFalse(failure.textIndex().isPresent());
    }

    @Test
    void refusesTheBatchWhenTheModelIsReplacedDuringTheRequest() {
        engine.identities.add(engineIdentity("0.32.0", DIGEST_B));
        assertEquals(Code.UNAVAILABLE, refusal(List.of("a")));
    }

    @Test
    void refusesTheBatchWhenTheEngineVersionChangesDuringTheRequest() {
        engine.identities.add(engineIdentity("0.40.21", DIGEST_A));
        assertEquals(Code.UNAVAILABLE, refusal(List.of("a")));
    }

    @Test
    void namesTheEngineAfterItsOwnVersionWhenItIsNotQualified() throws InterruptedException {
        engine.identities.clear();
        engine.identities.add(engineIdentity("0.40.22", DIGEST_A));
        EmbedUseCase.Embedding embedding = useCase.execute(MINOS, List.of("a"), System.nanoTime());
        assertEquals("ollama/0.40.22", embedding.signature().engine());
    }

    @Test
    void namesTheReferenceVersionForAnEquivalentEngine() throws InterruptedException {
        engine.identities.clear();
        engine.identities.add(engineIdentity("0.40.21", DIGEST_A));
        assertEquals("ollama/0.32.0", useCase.execute(MINOS, List.of("a"), System.nanoTime()).signature().engine());
    }

    @Test
    void reportsEngineFailuresWithoutRetry() {
        for (Code code : List.of(Code.UNAVAILABLE, Code.BAD_RESPONSE, Code.TIMEOUT)) {
            engine.journal.clear();
            engine.embedFailure = code;
            assertEquals(code, refusal(List.of("a")));
            assertEquals(List.of("identity", "embed1"), engine.journal);
            assertEquals(0, gate.active());
        }
    }

    private EmbedUseCase profiled(int dimension, String minimumVersion) {
        engine.identities.clear();
        engine.identities.add(engineIdentity("0.32.0", "sha256:" + TestProfiles.DIGEST));
        VectorPolicy published = VectorPolicy.of(TestProfiles.embedding(dimension, minimumVersion), "0.32.0", Set.of());
        return new EmbedUseCase(clients, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                Optional.of(new EmbedUseCase.Engine(published, engine)));
    }

    private Code refusal(EmbedUseCase profiled) {
        Code code = assertThrows(GatewayFailure.class, () -> profiled.execute(MINOS, List.of("a"), System.nanoTime())).code();
        assertEquals(0, gate.active() + gate.queued());
        return code;
    }

    @Test
    void VEC_10_S1_servesTheDimensionTheProfileDeclares() throws InterruptedException {
        EmbedUseCase.Embedding embedding = profiled(2, "0.32.0").execute(MINOS, List.of("a"), System.nanoTime());
        assertEquals(2, embedding.signature().dimension());
        assertEquals(List.of("identity", "embed1", "identity"), engine.journal);
    }

    @Test
    void VEC_10_S2_refusesAnotherDimensionAndGivesTheSlotBack() {
        for (int declared : new int[] {1, 3}) {
            assertEquals(Code.BAD_RESPONSE, refusal(profiled(declared, null)));
        }
    }

    @Test
    void VEC_12_S3_refusesAnotherDigestWithoutInferenceThenServesTheRestoredOne() throws InterruptedException {
        EmbedUseCase profiled = profiled(2, null);
        engine.identities.set(0, engineIdentity("0.32.0", DIGEST_B));
        assertEquals(Code.UNAVAILABLE, refusal(profiled));
        assertEquals(List.of("identity"), engine.journal);
        engine.identities.set(0, engineIdentity("0.32.0", "sha256:" + TestProfiles.DIGEST));
        assertEquals(1, profiled.execute(MINOS, List.of("a"), System.nanoTime()).vectors().size());
    }

    @Test
    void VEC_12_S4_refusesAnOlderEngineWithoutInference() {
        assertEquals(Code.UNAVAILABLE, refusal(profiled(2, "0.32.1")));
        assertEquals(List.of("identity"), engine.journal);
    }

    @Test
    void VEC_12_refusesAProfiledModelReplacedDuringTheBatch() {
        EmbedUseCase profiled = profiled(2, null);
        engine.identities.add(engineIdentity("0.32.0", DIGEST_B));
        assertEquals(Code.UNAVAILABLE, refusal(profiled));
        assertEquals(List.of("identity", "embed1", "identity"), engine.journal);
    }

    @Test
    void namesTheProfileOfThePolicyOnly() {
        assertEquals(Optional.of(TestProfiles.embedding(2, null)), profiled(2, null).profile());
        assertEquals(Optional.empty(), useCase.profile());
        assertEquals(Optional.empty(), new EmbedUseCase(clients, TestClients.admitter(gate, Duration.ofMillis(50), Duration.ofSeconds(5)),
                Optional.empty()).profile());
    }

    @Test
    void refusesAnExpiredRequestWithoutCallingTheEngine() {
        assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class,
                () -> useCase.execute(MINOS, List.of("a"), System.nanoTime() - Duration.ofSeconds(6).toNanos())).code());
        assertEquals(List.of(), engine.journal);
    }

    @Test
    void refusesWhenTheWaitExceedsItsBound() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            assertEquals(Code.BUSY, refusal(List.of("a")));
        }
        assertEquals(List.of(), engine.journal);
    }

    @Test
    void aWaitCutShortByTheTotalTimeIsATimeout() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            long received = System.nanoTime() - Duration.ofSeconds(5).minusMillis(20).toNanos();
            assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> useCase.execute(MINOS, List.of("a"), received)).code());
        }
        assertEquals(0, gate.queued());
    }
}
