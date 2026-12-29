package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What the adapter sends for a batch of texts, and every answer of the engine it refuses. Texts are synthetic. */
@Timeout(20)
class OllamaEmbeddingsTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final String EMBED = "/api/embed";
    private static final List<String> TEXTS = List.of("un", "deux");
    private static final ObjectMapper JSON = new ObjectMapper();

    private ScriptedEngine engine;
    private OllamaEmbeddings vectors;

    @BeforeEach
    void start() throws IOException {
        engine = new ScriptedEngine("vecteurs:v1");
        vectors = new OllamaEmbeddings(new OllamaEmbeddings.Settings(engine.address(), Set.of(), "vecteurs:v1"), JSON);
    }

    @AfterEach
    void stop() {
        engine.close();
    }

    @Test
    void sendsTheBatchWithoutTruncationAndKeepsTheOrderOfTheVectors() throws Exception {
        engine.answer(EMBED, "{\"embeddings\":[[0.5,1],[-0.25,0]]}");
        assertEquals(List.of(List.of(0.5, 1.0), List.of(-0.25, 0.0)), vectors.embed(TEXTS, ENOUGH));
        assertEquals(JSON.readTree("{\"model\":\"vecteurs:v1\",\"input\":[\"un\",\"deux\"],\"truncate\":false}"), JSON.readTree(engine.lastBody(EMBED)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"?", "{}", "{\"embeddings\":1}", "{\"embeddings\":[1]}", "{\"embeddings\":[[0.5],{}]}", "{\"embeddings\":[[\"0.5\"]]}",
        "{\"embeddings\":[[0.5,null]]}"})
    void refusesAnAnswerThatHoldsAnythingButNumbers(String answer) {
        engine.answer(EMBED, answer);
        assertEquals(Code.BAD_RESPONSE, batchFailure());
    }

    @ParameterizedTest
    @CsvSource({
        "400,the input length exceeds the context length,CONTEXT_LIMIT", "413,the input length exceeds the context length,CONTEXT_LIMIT",
        "400,Input exceeds maximum context length,CONTEXT_LIMIT", "400,invalid input,BAD_RESPONSE", "413,too large,BAD_RESPONSE",
        "500,the input length exceeds the context length,UNAVAILABLE", "404,model not found,UNAVAILABLE"})
    void tellsATextAboveTheContextFromAnyOtherRefusal(int status, String error, Code expected) {
        engine.answer(EMBED, status, "{\"error\":\"" + error + "\"}");
        assertEquals(expected, batchFailure());
    }

    @Test
    void takesAnUnreadableRefusalForABadResponse() {
        engine.answer(EMBED, 400, "?");
        assertEquals(Code.BAD_RESPONSE, batchFailure());
    }

    @Test
    void identifiesTheEngineAndTheModelWithOrWithoutThePrefixOfTheDigest() throws InterruptedException {
        EngineIdentity expected = new EngineIdentity("ollama", "0.32.0", "sha256:" + TestProfiles.DIGEST);
        assertEquals(expected, vectors.identity(ENOUGH));
        list("sha256:" + TestProfiles.DIGEST);
        assertEquals(expected, vectors.identity(ENOUGH));
    }

    @Test
    void refusesAnIdentityItCannotReadOrAnEngineWhoseCloudIsNotDisabled() {
        list("abc");
        assertEquals(Code.BAD_RESPONSE, identityFailure());
        list(TestProfiles.DIGEST);
        engine.answer("/api/version", "{}");
        assertEquals(Code.BAD_RESPONSE, identityFailure());
        engine.answer("/api/status", "{}");
        engine.forget();
        assertEquals(Code.UNAVAILABLE, identityFailure());
        assertEquals(List.of("/api/status"), engine.paths());
    }

    @Test
    void loadsTheModelWithAnEmptyBatch() throws Exception {
        engine.answer(EMBED, "{\"embeddings\":[]}");
        vectors.modelLoad().run(ENOUGH);
        assertEquals(JSON.readTree("{\"model\":\"vecteurs:v1\",\"input\":[]}"), JSON.readTree(engine.lastBody(EMBED)));
        assertTrue(vectors.modelLoad().done(ENOUGH));
        engine.answer("/api/ps", "{\"models\":[]}");
        assertFalse(vectors.modelLoad().done(ENOUGH));
    }

    private void list(String digest) {
        engine.answer("/api/tags", "{\"models\":[{\"name\":\"vecteurs:v1\",\"digest\":\"" + digest + "\"}]}");
    }

    private Code batchFailure() {
        return failure(() -> vectors.embed(TEXTS, ENOUGH));
    }

    private Code identityFailure() {
        return failure(() -> vectors.identity(ENOUGH));
    }

    private static Code failure(Executable call) {
        return assertThrows(GatewayFailure.class, call).code();
    }
}
