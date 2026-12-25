package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.VectorSignature;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Contract of {@code POST /v1/vectors} against the local engine of the tests. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class VectorContractTest {

    private static final String MINOS = "test-token-minos";
    private static final String ARGOS = "test-token-argos";
    private static final String SECRET_TEXT = "Le dossier SENTINELLE-42 contient trois faits.";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path EXAMPLES = Path.of("..", "..", "docs", "api", "exemples.json");

    @Inject
    AdmissionGate gate;

    @TestHTTPResource("/v1/vectors")
    URI endpoint;

    @BeforeEach
    void idle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
        FakeEngine.reset();
    }

    private static String batch(String... texts) {
        try {
            return JSON.writeValueAsString(java.util.Map.of("texts", Arrays.asList(texts)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ValidatableResponse post(String token, String body) {
        return given().auth().oauth2(token).contentType("application/json").body(body).post("/v1/vectors").then();
    }

    private static ValidatableResponse vectors(String... texts) {
        return post(MINOS, batch(texts));
    }

    private static void refused(ValidatableResponse response, int status, String code) {
        response.statusCode(status).body("code", equalTo(code)).body("requestId", notNullValue()).body("$", not(hasKey("vectors")))
                .body("$", not(hasKey("signature")));
    }

    private static String signatureId(ValidatableResponse response) {
        return response.extract().path("signature.id");
    }

    @Test
    void VEC_01_S1_returnsOneVectorPerTextInOrderEvenWithAccentsAndDuplicates() throws IOException {
        ValidatableResponse response = vectors("Été à côté.", "Été à côté.", "Fenêtre.").statusCode(200)
                .body("requestId", notNullValue()).body("vectors", hasSize(3)).header("Server-Timing", notNullValue());
        JsonNode body = JSON.readTree(response.extract().asString());
        assertEquals(body.get("vectors").get(0), body.get("vectors").get(1));
        assertNotEquals(body.get("vectors").get(0), body.get("vectors").get(2));
        for (JsonNode vector : body.get("vectors")) {
            assertEquals(4, vector.size());
            vector.forEach(value -> assertTrue(value.isNumber()));
        }
        assertEquals(1, FakeEngine.embedCalls());
        String sent = FakeEngine.get("embed.body");
        assertTrue(sent.contains("\"truncate\":false"), sent);
        assertTrue(sent.contains("approved-embed:latest"), sent);
        assertTrue(sent.indexOf("Été à côté.") < sent.indexOf("Fenêtre."), sent);
    }

    @Test
    void VEC_01_countsTheLengthOfATextInCodePointsAndTakesTheContractBlanksAsBlank() {
        String emoji = new String(Character.toChars(0x1F600));
        vectors(emoji.repeat(7_000)).statusCode(200).body("vectors", hasSize(1));
        vectors(emoji.repeat(12_000)).statusCode(200);
        refused(vectors(emoji.repeat(12_001)), 400, "INVALID_INPUT");
        refused(vectors("\u00A0"), 400, "INVALID_INPUT");
        refused(vectors("a", "\uFEFF\u3000"), 400, "INVALID_INPUT");
        assertEquals(2, FakeEngine.embedCalls());
    }

    @Test
    void VEC_01_acceptsTheLargestBatchAndTheLongestText() {
        String[] texts = new String[32];
        Arrays.fill(texts, "a".repeat(100));
        vectors(texts).statusCode(200).body("vectors", hasSize(32));
        vectors("é".repeat(12_000)).statusCode(200).body("vectors", hasSize(1));
    }

    @Test
    void VEC_02_S1_refusesAMissingVectorWholeAndWithoutRetry() {
        FakeEngine.set("embed.answer", "{\"embeddings\":[[0.6,0.8,0,0]]}");
        refused(vectors("a", "b"), 502, "BAD_RESPONSE");
        assertEquals(1, FakeEngine.embedCalls());
        assertEquals(0, gate.active());
    }

    @Test
    void VEC_02_refusesEveryIncompleteOrIllFormedResult() {
        List<String> answers = List.of("{\"embeddings\":[[0.6,0.8,0,0],[0.6,0.8,0,0],[0.6,0.8,0,0]]}",
                "{\"embeddings\":[[0.6,0.8,0,0],[0.6,0.8,0]]}", "{\"embeddings\":[[0.6,0.8,0],[0.6,0.8,0,0]]}",
                "{\"embeddings\":[[0.6,0.8,0,0],[]]}", "{\"embeddings\":[[1e999,0,0,0],[0.6,0.8,0,0]]}",
                "{\"embeddings\":[[1.2,1.6,0,0],[0.6,0.8,0,0]]}", "{\"embeddings\":[[0.6,\"NaN\",0,0],[0.6,0.8,0,0]]}",
                "{\"embeddings\":[[0.6,null,0,0],[0.6,0.8,0,0]]}", "{\"embeddings\":[0.6,0.8]}", "{\"embeddings\":{}}",
                "{\"embeddings\":[]}", "{}", "not json", "{\"embeddings\":[[0.6,0.8,0,0],[0.6,0.8,0,0]]} suite",
                "{\"embeddings\":[" + "[0.6,0.8,0,0],".repeat(700_000) + "[0.6,0.8,0,0]]}");
        for (String answer : answers) {
            FakeEngine.set("embed.answer", answer);
            refused(vectors("a", "b"), 502, "BAD_RESPONSE");
        }
        assertEquals(answers.size(), FakeEngine.embedCalls());
    }

    @Test
    void VEC_02_reportsEngineErrorsAndTimeoutsWithoutRetry() {
        FakeEngine.set("embed.answer", "{\"error\":\"panne\"}");
        FakeEngine.set("embed.status", "500");
        refused(vectors("a"), 503, "UNAVAILABLE");
        FakeEngine.set("embed.answer", "");
        FakeEngine.set("embed.status", "200");
        FakeEngine.set("embed.delay", "2500");
        refused(vectors("a"), 504, "TIMEOUT");
        assertEquals(2, FakeEngine.embedCalls());
        assertEquals(0, gate.active());
    }

    @Test
    void T08_twoManifestsOfTheSameDimensionGiveTwoSignatures() {
        ValidatableResponse first = vectors("a").statusCode(200).body("signature.dimension", equalTo(4));
        FakeEngine.set("tags.digest", FakeEngine.OTHER_DIGEST);
        ValidatableResponse second = vectors("a").statusCode(200).body("signature.dimension", equalTo(4));
        assertNotEquals(signatureId(first), signatureId(second));
        assertEquals("sha256:" + FakeEngine.DIGEST, first.extract().path("signature.model"));
        assertEquals("sha256:" + FakeEngine.OTHER_DIGEST, second.extract().path("signature.model"));
    }

    @Test
    void VEC_03_publishesTheSevenFieldsOfTheSignatureAndTheIdentifierDerivedFromThem() {
        ValidatableResponse response = vectors("a").statusCode(200).body("signature.format", equalTo(1))
                .body("signature.normalization", equalTo("l2")).body("signature.preparation", equalTo("raw-1"))
                .body("signature.engine", equalTo("ollama/0.32.0")).body("signature.dimension", equalTo(4));
        VectorSignature expected = VectorSignature.of("sha256:" + FakeEngine.DIGEST, 4, "ollama/0.32.0");
        assertEquals(expected.id(), signatureId(response));
        assertEquals(7, response.extract().jsonPath().getMap("signature").size());
    }

    @Test
    void VEC_03_giveTheReferenceEngineToAnEquivalentVersionAndItsOwnVersionToAnotherOne() {
        String reference = signatureId(vectors("a").statusCode(200));
        FakeEngine.set("version", "0.40.21");
        assertEquals(reference, signatureId(vectors("a").statusCode(200).body("signature.engine", equalTo("ollama/0.32.0"))));
        FakeEngine.set("version", "0.40.22");
        ValidatableResponse unqualified = vectors("a").statusCode(200).body("signature.engine", equalTo("ollama/0.40.22"));
        assertNotEquals(reference, signatureId(unqualified));
    }

    @Test
    void VEC_03_refusesTheBatchWhenTheModelOrTheEngineIsReplacedDuringTheRequest() {
        FakeEngine.set("next.digest", FakeEngine.OTHER_DIGEST);
        refused(vectors("a"), 503, "UNAVAILABLE");
        FakeEngine.set("next.digest", "");
        FakeEngine.set("next.version", "0.40.21");
        refused(vectors("a"), 503, "UNAVAILABLE");
        assertEquals(2, FakeEngine.embedCalls());
    }

    @Test
    void VEC_03_refusesAnEngineWithoutTheApprovedModelOrWithAnUnreadableIdentityWithoutInference() {
        FakeEngine.set("tags.model", "another-model:latest");
        refused(vectors("a"), 503, "UNAVAILABLE");
        FakeEngine.set("tags.model", FakeEngine.EMBED_MODEL);
        for (String digest : List.of("", "0a109f", "md5:" + "a".repeat(32), "A".repeat(64))) {
            FakeEngine.set("tags.digest", digest);
            refused(vectors("a"), 502, "BAD_RESPONSE");
        }
        FakeEngine.set("tags.digest", FakeEngine.DIGEST);
        FakeEngine.set("version", "not a version");
        refused(vectors("a"), 502, "BAD_RESPONSE");
        FakeEngine.set("version", "0.32.0");
        FakeEngine.set("version.status", "500");
        refused(vectors("a"), 503, "UNAVAILABLE");
        assertEquals(0, FakeEngine.embedCalls());
    }

    @Test
    void VEC_03_acceptsTheDigestWithItsPrefix() {
        FakeEngine.set("tags.digest", "sha256:" + FakeEngine.DIGEST);
        vectors("a").statusCode(200).body("signature.model", equalTo("sha256:" + FakeEngine.DIGEST));
    }

    @Test
    void sendsNothingToAnEngineWhoseCloudIsNotDisabled() {
        for (String status : List.of("{\"cloud\":{\"disabled\":false,\"source\":\"none\"}}", "{}", "not json")) {
            FakeEngine.set("cloud", status);
            vectors(SECRET_TEXT).statusCode(org.hamcrest.Matchers.anyOf(equalTo(503), equalTo(502)));
        }
        assertEquals(0, FakeEngine.embedCalls());
    }

    @Test
    void VEC_04_S1_refusesATextAboveTheContextWithItsPositionAndNoVectorNorExcerpt() {
        FakeEngine.set("embed.limit", "30");
        String tooLong = "SENTINELLE " + "x".repeat(40);
        String body = given().auth().oauth2(MINOS).contentType("application/json").body(batch("court", tooLong, tooLong + "2"))
                .post("/v1/vectors").then().statusCode(422).body("code", equalTo("CONTEXT_LIMIT")).body("textIndex", equalTo(1))
                .body("requestId", notNullValue()).extract().asString();
        assertFalse(body.contains("SENTINELLE") || body.contains("vectors") || body.contains("signature"), body);
        // One call for the batch, then the texts one by one up to the first that overflows.
        assertEquals(3, FakeEngine.embedCalls());
        assertEquals(0, gate.active());
    }

    @Test
    void VEC_06_S1_aDeadlineThatExpiresWhileLocatingTheTextIsATimeoutWithoutPosition() {
        FakeEngine.set("embed.limit", "5");
        FakeEngine.set("embed.delay", "600");
        // The batch and the first text take 1.2 s of the 1.5 s allowed: the second text cannot be answered in time.
        ValidatableResponse response = vectors("ok", "toolong");
        refused(response, 504, "TIMEOUT");
        response.body("$", not(hasKey("textIndex")));
        assertEquals(0, gate.active() + gate.queued());
        FakeEngine.set("embed.delay", "0");
        vectors("ok").statusCode(200);
    }

    @Test
    void VEC_04_recognisesTheOtherRefusalsOfAnOverflow() {
        FakeEngine.set("embed.limit", "5");
        FakeEngine.set("embed.overflow", "{\"error\":\"input exceeds maximum context length\"}");
        vectors("ok", "toolong").statusCode(422).body("textIndex", equalTo(1));
        FakeEngine.set("embed.overflow.status", "413");
        vectors("toolong", "ok").statusCode(422).body("textIndex", equalTo(0));
    }

    @Test
    void VEC_04_doesNotTakeAnotherRefusalForAnOverflow() {
        FakeEngine.set("embed.limit", "5");
        for (String refusal : List.of("{\"error\":\"model not found\"}", "{\"error\":42}", "not json", "{}")) {
            for (String status : List.of("400", "413")) {
                FakeEngine.set("embed.overflow", refusal);
                FakeEngine.set("embed.overflow.status", status);
                refused(vectors("toolong"), 502, "BAD_RESPONSE");
            }
        }
    }

    @Test
    void VEC_04_neverTruncatesAndFailsWhenTheBatchOverflowsAndNoTextDoesAlone() {
        FakeEngine.set("embed.batch-limit", "4");
        refused(vectors("aaa", "bbb"), 502, "BAD_RESPONSE");
        // The batch, then each text alone.
        assertEquals(3, FakeEngine.embedCalls());
        assertTrue(FakeEngine.get("embed.body").contains("\"truncate\":false"));
    }

    @Test
    void VEC_05_S1_refusesAModelAnAddressOrAnyOtherPropertyWithoutInference() {
        for (String body : List.of("{\"texts\":[\"a\"],\"model\":\"autre\"}", "{\"texts\":[\"a\"],\"url\":\"http://example.invalid\"}",
                "{\"texts\":[\"a\"],\"dimensions\":256}", "{\"texts\":[\"a\"],\"truncate\":true}",
                "{\"texts\":[\"a\"],\"provider\":\"x\"}", "{\"texts\":[\"a\"],\"client\":\"x\"}", "{\"model\":\"autre\"}")) {
            refused(post(MINOS, body), 400, "INVALID_INPUT");
        }
        assertEquals(0, FakeEngine.embedCalls());
    }

    @Test
    void refusesInvalidBodiesWithoutInference() {
        for (String body : List.of("", "{", "[]", "{}", "{\"texts\":[]}", "{\"texts\":\"a\"}", "{\"texts\":[1]}", "{\"texts\":[null]}",
                "{\"texts\":[\"a\",\"\"]}", "{\"texts\":[\" \"]}", "{\"texts\":[[\"a\"]]}", "{\"texts\":[\"a\"]} {}",
                batch(Collections.nCopies(33, "a").toArray(String[]::new)), batch("a".repeat(12_001)))) {
            refused(post(MINOS, body), 400, "INVALID_INPUT");
        }
        refused(post(MINOS, batch(Collections.nCopies(32, "é".repeat(12_000)).toArray(String[]::new))), 413, "TOO_LARGE");
        refused(given().auth().oauth2(MINOS).contentType("text/plain").body("a").post("/v1/vectors").then(), 415, "UNSUPPORTED_MEDIA");
        assertEquals(0, FakeEngine.embedCalls());
    }

    @Test
    void followsTheExamplesOfTheContract() throws IOException {
        int valid = 0;
        int invalid = 0;
        for (JsonNode example : JSON.readTree(Files.readAllBytes(EXAMPLES)).get("cases")) {
            if (!"VectorInput".equals(example.get("schema").textValue())) {
                continue;
            }
            ValidatableResponse response = post(MINOS, example.get("value").toString());
            if (example.get("valid").booleanValue()) {
                response.statusCode(200);
                valid++;
            } else {
                refused(response, 400, "INVALID_INPUT");
                invalid++;
            }
        }
        assertTrue(valid >= 2 && invalid >= 10, valid + " valid, " + invalid + " invalid");
    }

    @Test
    void refusesUnknownAndUngrantedClientsWithoutInference() {
        refused(given().contentType("application/json").body(batch("a")).post("/v1/vectors").then(), 401, "UNAUTHENTICATED");
        refused(post("wrong", batch("a")), 401, "UNAUTHENTICATED");
        refused(post(ARGOS, batch("a")), 403, "FORBIDDEN");
        refused(post("test-token-morpheus", batch("a")), 403, "FORBIDDEN");
        refused(given().auth().oauth2(MINOS).contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then(), 403,
                "FORBIDDEN");
        assertEquals(0, FakeEngine.embedCalls());
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void admitsABatchBehindTheSlotOfTheSummaries() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ZERO)) {
            refused(vectors("a"), 429, "BUSY");
        }
        assertEquals(0, FakeEngine.embedCalls());
        vectors("a").statusCode(200);
    }

    @Test
    void aClientThatLeavesFreesItsSlotAndIsLoggedAsCancelled() throws InterruptedException {
        List<String> lines = new CopyOnWriteArrayList<>();
        Handler capture = new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                lines.add(logRecord.getMessage() + " " + Arrays.toString(logRecord.getParameters()));
            }

            @Override
            public void flush() {
                // Records are kept in memory.
            }

            @Override
            public void close() {
                // Nothing to release.
            }
        };
        Logger root = Logger.getLogger("");
        root.addHandler(capture);
        try (HttpClient client = HttpClient.newHttpClient()) {
            FakeEngine.set("embed.delay", "1400");
            HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofMillis(200)).header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + MINOS).POST(HttpRequest.BodyPublishers.ofString(batch("a"))).build();
            assertThrows(HttpTimeoutException.class, () -> client.send(request, HttpResponse.BodyHandlers.ofString()));
            long start = System.nanoTime();
            while (gate.active() + gate.queued() > 0) {
                Thread.sleep(5);
            }
            assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() < 900, "slot held until the engine answered");
            long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (lines.stream().noneMatch(line -> line.contains("outcome=CANCELLED")) && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
        } finally {
            root.removeHandler(capture);
        }
        assertTrue(lines.stream().anyMatch(line -> line.contains("vectors client=minos token=current outcome=CANCELLED")), lines.toString());
        assertEquals(1, FakeEngine.embedCalls());
    }

    @Test
    void logsNeitherTextNorVectorNorTokenNorSignatureFields() {
        List<String> lines = new CopyOnWriteArrayList<>();
        Handler capture = new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                lines.add(logRecord.getMessage() + " " + Arrays.toString(logRecord.getParameters()));
            }

            @Override
            public void flush() {
                // Records are kept in memory.
            }

            @Override
            public void close() {
                // Nothing to release.
            }
        };
        Logger root = Logger.getLogger("");
        root.addHandler(capture);
        try {
            vectors(SECRET_TEXT).statusCode(200);
            post(MINOS, "{\"texts\":[\"SENTINELLE-42").statusCode(400);
            post("wrong-SENTINELLE", batch(SECRET_TEXT)).statusCode(401);
            FakeEngine.set("embed.limit", "5");
            vectors(SECRET_TEXT).statusCode(422);
            FakeEngine.set("embed.answer", "{\"embeddings\":[[0.6,0.8,0,0]]}");
            vectors(SECRET_TEXT, SECRET_TEXT).statusCode(502);
        } finally {
            root.removeHandler(capture);
        }
        String all = String.join("\n", lines);
        assertTrue(all.contains("vectors client="), all);
        for (String forbidden : List.of("SENTINELLE", "test-token", "0.6", "0.8", "sha256:" + FakeEngine.DIGEST)) {
            assertFalse(all.contains(forbidden), forbidden);
        }
    }
}
