package io.heimdall.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Vectors reach the application only in the space it expects, one per text. */
@Timeout(60)
class VectorSpaceTest {

    private static final String SPACE = "sha256:" + "a".repeat(64);
    private static final String OTHER = "sha256:" + "b".repeat(64);
    private static final List<String> TEXTS = List.of("Premier.", "Second.");

    private TrialGateway gateway;

    @BeforeEach
    void start() throws IOException {
        gateway = new TrialGateway();
    }

    @AfterEach
    void stop() throws IOException {
        gateway.close();
    }

    @Test
    void REL_04_S1_handsOverTheVectorsInTheOrderOfTheTexts() throws InterruptedException {
        gateway.then(answer(SPACE, 2, "[[0.6,0.8],[1,0]]"));
        Vectors vectors = gateway.client().build().embed(TEXTS, ExpectedSpace.known(SPACE));
        assertEquals(2, vectors.size());
        assertArrayEquals(new double[] {0.6, 0.8}, vectors.get(0));
        assertArrayEquals(new double[] {1, 0}, vectors.get(1));
        assertEquals("{\"texts\":[\"Premier.\",\"Second.\"]}", gateway.requests().getFirst().body());
    }

    @Test
    void REL_04_S2_refusesAnotherSpaceAndNamesBoth() {
        gateway.then(answer(OTHER, 2, "[[0.6,0.8],[1,0]]"));
        SpaceMismatch mismatch = assertThrows(SpaceMismatch.class,
                () -> gateway.client().build().embed(TEXTS, ExpectedSpace.known(SPACE)));
        assertEquals(SPACE, mismatch.expected());
        assertEquals(OTHER, mismatch.received());
        assertEquals("Vector space " + OTHER + " received, " + SPACE + " expected", mismatch.getMessage());
        assertEquals(1, gateway.requests().size());
    }

    @Test
    void REL_04_S3_handsOverTheIdentifierOfAFirstReading() throws InterruptedException {
        gateway.then(answer(OTHER, 2, "[[0.6,0.8],[1,0]]"));
        Vectors vectors = gateway.client().build().embed(TEXTS, ExpectedSpace.firstReading());
        assertEquals(OTHER, vectors.signature().id());
        assertEquals(2, vectors.size());
    }

    @Test
    void asksForAnExpectationBeforeItSends() {
        assertThrows(NullPointerException.class, () -> gateway.client().build().embed(TEXTS, null));
        assertEquals(List.of(), gateway.requests());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "sha256:abc", "nomic-embed-text"})
    void refusesAnExpectationThatIsNoIdentifier(String value) {
        assertThrows(IllegalArgumentException.class, () -> ExpectedSpace.known(value));
    }

    /** A missing, extra, short, empty or non finite vector would shift or spoil an index. */
    @ParameterizedTest
    @ValueSource(strings = {"[[0.6,0.8]]", "[[0.6,0.8],[1,0],[0,1]]", "[[0.6,0.8],[1]]", "[[0.6,0.8],[1,0,0]]", "[[0.6,0.8],[1,1e999]]",
            "[[0.6,0.8],[1,\"0\"]]", "[[0.6,0.8],[1,null]]", "[[0.6,0.8],{}]", "{}", "null"})
    void refusesVectorsThatDoNotMatchTheTexts(String vectors) {
        gateway.then(answer(SPACE, 2, vectors));
        assertThrows(UnexpectedAnswer.class, () -> gateway.client().build().embed(TEXTS, ExpectedSpace.known(SPACE)));
    }

    @Test
    void refusesASpaceWithoutDimensionOrWithAnotherKindOfIdentifier() {
        gateway.then(answer(SPACE, 0, "[[],[]]")).then(answer("BALISE", 2, "[[0.6,0.8],[1,0]]"));
        assertThrows(UnexpectedAnswer.class, () -> gateway.client().build().embed(TEXTS, ExpectedSpace.firstReading()));
        UnexpectedAnswer answer = assertThrows(UnexpectedAnswer.class,
                () -> gateway.client().build().embed(TEXTS, ExpectedSpace.known(SPACE)));
        assertTrue(!answer.getMessage().contains("BALISE"));
    }

    @Test
    void anApplicationCannotChangeTheVectorsItShares() throws InterruptedException {
        gateway.then(answer(SPACE, 2, "[[0.6,0.8],[1,0]]"));
        Vectors vectors = gateway.client().build().embed(TEXTS, ExpectedSpace.known(SPACE));
        vectors.get(0)[0] = 42;
        assertEquals(0.6, vectors.get(0)[0]);
    }

    private static TrialGateway.Answer answer(String id, int dimension, String vectors) {
        return TrialGateway.json(200, """
                {"requestId":"7c1d36d9-089b-469d-836c-443cb22a8cdc","signature":{"id":"%s","format":1,"model":"%s","dimension":%d,\
                "normalization":"l2","preparation":"raw-1","engine":"ollama/0.32.0"},"vectors":%s}""".formatted(id, SPACE, dimension, vectors));
    }
}
