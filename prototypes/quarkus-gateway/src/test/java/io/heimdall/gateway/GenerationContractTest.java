package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Scenarios of GNR-01 to GNR-10 through the HTTP contract, on the simulated engine. Instructions and texts are synthetic. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class GenerationContractTest {

    private static final String PATH = "/v1/generations";
    private static final String ATLAS = "test-token-atlas-test-token-atlas";
    private static final String BOREALIS = "test-token-borealis-test-token-borealis";
    private static final String INSTRUCTION = "Consigne synthétique BALISE-CONSIGNE-17 : réponds en une phrase.";
    private static final String TEXT = "Le dossier BALISE-TEXTE-42 contient trois faits.";
    private static final List<String> MARKERS = List.of("BALISE-CONSIGNE", "BALISE-TEXTE", "test-token", "Trois faits");
    /** Schema of the kind ARGOS sends: an array of integers and a date. */
    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{\"projets\":{\"type\":\"array\",\"items\":"
            + "{\"type\":\"integer\"}},\"dateEffet\":{\"type\":\"string\",\"format\":\"date\"}},\"required\":[\"projets\",\"dateEffet\"]}";
    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    AdmissionGate gate;

    @TestHTTPResource(PATH)
    URI endpoint;

    @BeforeEach
    void idle() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot: it must be over before a test counts the calls or holds the slot.
        PromptStrategyContractTest.awaitReadiness(200);
        awaitIdle();
        FakeEngine.reset();
    }

    @Test
    void GNR_01_S1_returnsATextForAnInstructionAndAText() {
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200).body("text", equalTo("Trois faits conservés."))
                .body("requestId", notNullValue()).body("$", aMapWithSize(2)).header("Server-Timing", notNullValue());
        assertEquals(1, FakeEngine.calls());
        assertTrue(FakeEngine.get("body").contains("\"stream\":false"));
        assertFalse(FakeEngine.get("body").contains("\"format\""));
    }

    @Test
    void GNR_01_S2_S3_acceptsTwelveThousandCodePointsTogetherAndRefusesOneMore() {
        String emoji = Character.toString(0x1F600);
        post(ATLAS, body("large", "a".repeat(2_000), "b".repeat(10_000))).statusCode(200);
        assertEquals(1, FakeEngine.calls());
        refused(post(ATLAS, body("large", "a".repeat(2_000), "b".repeat(10_001))), 400, "INVALID_INPUT");
        refused(post(ATLAS, body("large", emoji.repeat(2_000), emoji.repeat(10_001))), 400, "INVALID_INPUT");
        for (String blank : List.of("", " ", "\u00A0\uFEFF")) {
            refused(post(ATLAS, body("fiche", INSTRUCTION, blank)), 400, "INVALID_INPUT");
            refused(post(ATLAS, body("fiche", blank, TEXT)), 400, "INVALID_INPUT");
        }
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void GNR_01_S4_refusesABodyAboveItsBound() {
        String json = raw("fiche", "\"a\"", "\"b\"", null);
        String atTheBound = json + " ".repeat(65_536 - json.length());
        post(ATLAS, atTheBound).statusCode(200);
        refused(post(ATLAS, atTheBound + " "), 413, "TOO_LARGE");
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void GNR_02_S1_returnsAnObjectFollowingTheSchema() throws IOException {
        FakeEngine.set("answer", answer("{\\\"projets\\\":[1,3],\\\"dateEffet\\\":\\\"2027-01-03\\\"}"));
        post(ATLAS, raw("fiche", "\"a\"", "\"b\"", SCHEMA)).statusCode(200).body("output.projets", equalTo(List.of(1, 3)))
                .body("output.dateEffet", equalTo("2027-01-03")).body("requestId", notNullValue()).body("$", not(hasKey("text")));
        assertEquals(1, FakeEngine.calls());
        assertEquals(JSON.readTree(SCHEMA), JSON.readTree(FakeEngine.get("body")).path("format"));
    }

    @Test
    void GNR_02_S2_refusesASchemaOutsideTheSubsetWithoutInference() {
        String deep = "{\"type\":\"string\"}";
        for (int i = 0; i < 5; i++) {
            deep = "{\"type\":\"object\",\"properties\":{\"a\":" + deep + "}}";
        }
        for (String schema : List.of("null", "1", "[]", "{}", deep, "{\"type\":\"object\",\"properties\":{\"a\":{\"$ref\":\"#/x\"}}}",
                "{\"type\":\"object\",\"required\":[null]}", "{\"type\":\"object\",\"required\":[1]}",
                "{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\"}},\"required\":[\"a\",null]}",
                "{\"type\":\"object\",\"properties\":null}", "{\"type\":\"object\",\"additionalProperties\":null}",
                "{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"array\",\"items\":null}}}",
                "{\"$ref\":\"http://example.invalid/s.json\"}",
                "{\"type\":\"object\",\"properties\":{\"" + "a".repeat(4_096) + "\":{\"type\":\"string\"}}}")) {
            refused(post(ATLAS, raw("fiche", "\"a\"", "\"b\"", schema)), 400, "INVALID_INPUT");
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_02_S3_refusesAnAnswerThatDoesNotFollowTheSchemaWithoutRetry() {
        List<String> contents = List.of("Trois faits.", "[]", "{}", "{\\\"projets\\\":[\\\"un\\\"],\\\"dateEffet\\\":\\\"2027-01-03\\\"}",
                "{\\\"projets\\\":[1],\\\"dateEffet\\\":3}");
        for (String content : contents) {
            FakeEngine.set("answer", answer(content));
            refused(post(ATLAS, raw("fiche", "\"a\"", "\"b\"", SCHEMA)), 502, "BAD_RESPONSE").body("$", aMapWithSize(2));
        }
        assertEquals(contents.size(), FakeEngine.calls());
    }

    @Test
    void GNR_02_S5_refusesANumberThatIsNotFiniteWithoutRetry() {
        String schema = "{\"type\":\"object\",\"properties\":{\"n\":{\"type\":\"number\"}}}";
        FakeEngine.set("answer", answer("{\\\"n\\\":1e400}"));
        refused(post(ATLAS, raw("fiche", "\"a\"", "\"b\"", schema)), 502, "BAD_RESPONSE").body("$", aMapWithSize(2));
        assertEquals(1, FakeEngine.calls());
        FakeEngine.set("answer", answer("{\\\"n\\\":1.7976931348623157e308}"));
        assertEquals(Double.MAX_VALUE, post(ATLAS, raw("fiche", "\"a\"", "\"b\"", schema)).statusCode(200).extract().jsonPath().getDouble("output.n"));
    }

    @Test
    void GNR_03_S1_refusesAnyPropertyThatChoosesTheModelOrItsOptions() {
        for (String property : List.of("\"model\":\"autre\"", "\"options\":{\"temperature\":1}", "\"system\":\"autre\"",
                "\"stream\":true", "\"images\":[]", "\"keep_alive\":\"1h\"", "\"url\":\"http://example.invalid\"", "\"schema\":{}")) {
            String body = "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":\"b\"," + property + "}";
            refused(post(ATLAS, body), 400, "INVALID_INPUT");
        }
        for (String body : List.of("", "{", "[]", "{}", "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":1}",
                "{\"usage\":\"fiche\",\"instruction\":null,\"text\":\"b\"}", "{\"usage\":\"fiche\",\"instruction\":1,\"text\":\"b\"}",
                "{\"usage\":\"fiche\",\"instruction\":\"a\"}", raw("fiche", "\"a\"", "\"b\"", null) + " {}")) {
            refused(post(ATLAS, body), 400, "INVALID_INPUT");
        }
        refused(given().auth().oauth2(ATLAS).contentType("text/plain").body("a").post(PATH).then(), 415, "UNSUPPORTED_MEDIA");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_03_S2_callsTheModelOfEachApplicationForAUsageOfTheSameName() throws IOException {
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200);
        assertEquals("modele-fiche", sent().path("model").asText());
        post(BOREALIS, body("fiche", INSTRUCTION, TEXT)).statusCode(200);
        assertEquals("modele-borealis", sent().path("model").asText());
    }

    @Test
    void GNR_03_S3_callsTheModelAndTheOutputBoundOfEachUsage() throws IOException {
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200);
        assertEquals("modele-fiche", sent().path("model").asText());
        assertEquals(300, sent().path("options").path("num_predict").asInt());
        assertEquals(8_192, sent().path("options").path("num_ctx").asInt());
        post(ATLAS, body("analyse", INSTRUCTION, TEXT)).statusCode(200);
        assertEquals("modele-analyse", sent().path("model").asText());
        assertEquals(128, sent().path("options").path("num_predict").asInt());
        assertEquals(4_096, sent().path("options").path("num_ctx").asInt());
        assertEquals(0, sent().path("options").path("temperature").asInt(-1));
    }

    @Test
    void GNR_03_S4_refusesAMissingOrMalformedUsage() {
        refused(post(ATLAS, "{\"instruction\":\"a\",\"text\":\"b\"}"), 400, "INVALID_INPUT");
        refused(post(ATLAS, "{\"usage\":1,\"instruction\":\"a\",\"text\":\"b\"}"), 400, "INVALID_INPUT");
        for (String usage : List.of("", "Fiche", "fiche-", "modele:7b", "a b", "a".repeat(65))) {
            refused(post(ATLAS, body(usage, INSTRUCTION, TEXT)), 400, "INVALID_INPUT");
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_04_S1_refusesAnUnknownTokenThenAnApplicationWithoutTheRight() {
        refused(given().contentType("application/json").body(body("fiche", INSTRUCTION, TEXT)).post(PATH).then(), 401, "UNAUTHENTICATED");
        refused(post("wrong", body("fiche", INSTRUCTION, TEXT)), 401, "UNAUTHENTICATED");
        refused(post("test-token-argos-test-token-argos", body("fiche", INSTRUCTION, TEXT)), 403, "FORBIDDEN");
        refused(post("test-token-minos-test-token-minos", body("fiche", INSTRUCTION, TEXT)), 403, "FORBIDDEN");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_04_S2_refusesAlikeAUsageOfAnotherApplicationAndAnUnknownOne() {
        post(BOREALIS, body("reserve", INSTRUCTION, TEXT)).statusCode(200);
        FakeEngine.reset();
        Map<String, Object> other = refused(post(ATLAS, body("reserve", INSTRUCTION, TEXT)), 403, "FORBIDDEN").extract().jsonPath().getMap("$");
        Map<String, Object> unknown = refused(post(ATLAS, body("inconnu", INSTRUCTION, TEXT)), 403, "FORBIDDEN").extract().jsonPath().getMap("$");
        assertEquals(Set.of("requestId", "code"), other.keySet());
        assertEquals(other.keySet(), unknown.keySet());
        assertEquals(other.get("code"), unknown.get("code"));
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_04_S3_reportsAModelTheEngineDoesNotHold() {
        refused(post(ATLAS, body("absent", INSTRUCTION, TEXT)), 503, "UNAVAILABLE").body("$", aMapWithSize(2));
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_05_S1_sendsTheInstructionOfTheApplicationAsTheOnlySystemMessage() throws IOException {
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200);
        JsonNode messages = sent().path("messages");
        assertEquals(2, messages.size());
        assertEquals("system", messages.get(0).path("role").asText());
        assertEquals(INSTRUCTION, messages.get(0).path("content").asText());
        assertEquals("user", messages.get(1).path("role").asText());
        assertEquals(TEXT, messages.get(1).path("content").asText());
        assertFalse(sent().has("system"));
        assertFalse(sent().has("template"));
        assertFalse(FakeEngine.get("body").contains("Tu résumes"), "the instruction of the summary stays out");
    }

    @Test
    void GNR_05_S2_refusesAnInjectedRouteWithoutInstruction() {
        refused(post(ATLAS, body("fiche", null, TEXT)), 400, "INVALID_INPUT");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_05_S3_refusesAnInstructionOnAnEmbeddedRoute() {
        refused(post(BOREALIS, body("integre", INSTRUCTION, TEXT)), 400, "INVALID_INPUT");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_05_S4_sendsTheTextAloneToAnEmbeddedRoute() throws IOException {
        post(BOREALIS, body("integre", null, TEXT)).statusCode(200);
        JsonNode body = sent();
        assertEquals(FakeEngine.EMBEDDED_MODEL, body.path("model").asText());
        assertEquals(1, body.path("messages").size());
        assertEquals("user", body.path("messages").get(0).path("role").asText());
        assertEquals(TEXT, body.path("messages").get(0).path("content").asText());
        for (String field : new String[] {"system", "template", "options"}) {
            assertFalse(body.has(field), field);
        }
    }

    @Test
    void GNR_05_refusesARuntimeThatContradictsTheStrategyOfTheRoute() {
        FakeEngine.set("show." + FakeEngine.EMBEDDED_MODEL, "{}");
        refused(post(BOREALIS, body("integre", null, TEXT)), 503, "UNAVAILABLE");
        FakeEngine.set("show.modele-borealis", "{\"system\":\"Instruction synthétique intégrée.\"}");
        try {
            refused(post(BOREALIS, body("fiche", INSTRUCTION, TEXT)), 503, "UNAVAILABLE");
            FakeEngine.set("show.modele-borealis", "[]");
            refused(post(BOREALIS, body("fiche", INSTRUCTION, TEXT)), 502, "BAD_RESPONSE");
        } finally {
            System.clearProperty("fake-engine.show.modele-borealis");
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void PID_02_S1_PID_03_S1_servesTheQualifiedRuntimeOnTheOldestEngineItAccepts() {
        FakeEngine.set("version", "0.31.2");
        post(BOREALIS, body("integre", null, TEXT)).statusCode(200);
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void PID_02_S2_refusesAnotherRuntimeOfTheSameNameWithoutInferenceThenServesTheRestoredOne() {
        // The gateway logs changes of state only: another test may have left it with a refused runtime.
        post(BOREALIS, body("integre", null, TEXT)).statusCode(200);
        FakeEngine.reset();
        try (LogCapture log = new LogCapture("io.heimdall.gateway.ollama.RuntimeCheck")) {
            FakeEngine.set("runtime.digest", FakeEngine.OTHER_DIGEST);
            for (int i = 0; i < 2; i++) {
                refused(post(BOREALIS, body("integre", null, TEXT)), 503, "UNAVAILABLE").body("$", aMapWithSize(2))
                        .header("Heimdall-Profile", nullValue());
            }
            assertEquals(0, FakeEngine.calls());
            assertEquals(0, gate.active());
            FakeEngine.set("runtime.digest", FakeEngine.DIGEST);
            post(BOREALIS, body("integre", null, TEXT)).statusCode(200);
            assertEquals(List.of("profile runtime refused: profile=essai-generation version=0.1.0 cause=ANOTHER_DIGEST",
                    "profile runtime accepted again: profile=essai-generation version=0.1.0"), log.lines());
        }
    }

    @Test
    void PID_02_refusesAnUnreadableDigestAndARuntimeTheEngineDoesNotList() {
        for (String digest : List.of("", "0a109f422b47", "illisible")) {
            FakeEngine.set("runtime.digest", digest);
            refused(post(BOREALIS, body("integre", null, TEXT)), 503, "UNAVAILABLE");
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void PID_03_S2_refusesAnOlderOrUnreadableEngineWithoutInference() {
        for (String version : List.of("0.31.1", "0.9.0", "0.31.2-rc1", "", "illisible")) {
            FakeEngine.set("version", version);
            refused(post(BOREALIS, body("integre", null, TEXT)), 503, "UNAVAILABLE");
        }
        assertEquals(0, FakeEngine.calls());
    }

    /** The reads of the digest and of the version end with the request, which gives its slot back. */
    @Test
    void PID_02_PID_03_endsARequestWhoseEngineKeepsItsDigestOrItsVersionBack() {
        for (String held : List.of("tags.hold", "version.hold")) {
            FakeEngine.set(held, "1");
            refused(post(BOREALIS, body("integre", null, TEXT)), 504, "TIMEOUT").body("$", aMapWithSize(2))
                    .header("Heimdall-Profile", nullValue());
            assertEquals(0, gate.active(), held);
            FakeEngine.set(held, "0");
        }
        assertEquals(0, FakeEngine.calls());
        post(BOREALIS, body("integre", null, TEXT)).statusCode(200);
    }

    /** A base model has no manifest: neither its digest nor the engine version is read. */
    @Test
    void PID_02_comparesNothingForABaseModel() {
        FakeEngine.set("version", "0.0.1");
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200);
        assertEquals("0", FakeEngine.get("tags.calls"));
        assertEquals("0", FakeEngine.get("version.calls"));
    }

    @Test
    void PID_05_S1_namesTheProfileInTheAnswerAndInTheLog() {
        List<String> lines = PromptStrategyContractTest.capture(() -> post(BOREALIS, body("integre", null, TEXT)).statusCode(200)
                .header("Heimdall-Profile", equalTo("essai-generation@0.1.0")).body("$", aMapWithSize(2)));
        assertEquals(1, lines.stream().filter(line -> line.matches("generation client=borealis token=current usage=integre "
                + "profile=essai-generation version=0\\.1\\.0 outcome=OK queued_ms=\\d+ engine_ms=\\d+")).count(), lines.toString());
        String log = String.join("\n", lines);
        for (String hidden : List.of(FakeEngine.EMBEDDED_MODEL, "0a109f422b47", "Instruction synthétique")) {
            assertFalse(log.contains(hidden), hidden);
        }
    }

    @Test
    void PID_06_S1_S2_namesTheVersionOfTheProfileAsItsManifestWritesIt() {
        for (String usage : List.of("version-nue", "version-citee")) {
            List<String> lines = PromptStrategyContractTest.capture(() -> post(BOREALIS, body(usage, null, TEXT)).statusCode(200)
                    .header("Heimdall-Profile", equalTo("essai-" + usage + "@1.10")));
            assertEquals(1, lines.stream().filter(line -> line.startsWith("generation client=borealis token=current usage=" + usage
                    + " profile=essai-" + usage + " version=1.10 outcome=OK ")).count(), lines.toString());
        }
    }

    @Test
    void PID_05_S2_S3_namesNoProfileForABaseModelNorOnARefusal() {
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200).header("Heimdall-Profile", nullValue());
        refused(post(BOREALIS, body("integre", INSTRUCTION, TEXT)), 400, "INVALID_INPUT").header("Heimdall-Profile", nullValue());
        refused(post("wrong", body("integre", null, TEXT)), 401, "UNAUTHENTICATED").header("Heimdall-Profile", nullValue());
        refused(post(ATLAS, body("integre", null, TEXT)), 403, "FORBIDDEN").header("Heimdall-Profile", nullValue());
        refused(post(BOREALIS, body("integre", null, "a".repeat(4_000))), 422, "CONTEXT_LIMIT").header("Heimdall-Profile", nullValue());
        FakeEngine.set("answer", "{}");
        refused(post(BOREALIS, body("integre", null, TEXT)), 502, "BAD_RESPONSE").header("Heimdall-Profile", nullValue());
        FakeEngine.set("status", "500");
        refused(post(BOREALIS, body("integre", null, TEXT)), 503, "UNAVAILABLE").header("Heimdall-Profile", nullValue());
    }

    @Test
    void GNR_06_S1_refusesARequestAboveTheContextOfItsRouteWithoutAnyExcerpt() {
        String response = refused(post(ATLAS, body("etroit", INSTRUCTION, TEXT.repeat(20))), 422, "CONTEXT_LIMIT")
                .body("$", aMapWithSize(2)).extract().asString();
        MARKERS.forEach(marker -> assertFalse(response.contains(marker), marker));
        post(ATLAS, body("etroit", INSTRUCTION, TEXT)).statusCode(200);
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void GNR_06_countsTheInstructionOfAnEmbeddedRuntimeInTheContext() {
        FakeEngine.set("show." + FakeEngine.EMBEDDED_MODEL, "{\"system\":\"" + "i".repeat(2_000) + "\"}");
        // The engine cannot count the instruction: its bytes stand.
        FakeEngine.set("count.status", "500");
        // 2,000 bytes fit the 4,096 tokens of the profile; 2,000 more of its own instruction do not.
        refused(post(BOREALIS, body("integre", null, "a".repeat(2_000))), 503, "UNAVAILABLE");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_07_S1_refusesAnOutputCutAtTheTokenBound() {
        List<String> answers = List.of(FakeEngine.COMPLETE.replace("\"stop\"", "\"length\""), FakeEngine.COMPLETE.replace("true", "false"),
                "not json", "{}", answer(" "), answer("T".repeat(4_001)));
        for (String answer : answers) {
            FakeEngine.set("answer", answer);
            refused(post(ATLAS, body("fiche", INSTRUCTION, TEXT)), 502, "BAD_RESPONSE").body("$", aMapWithSize(2));
        }
        assertEquals(answers.size(), FakeEngine.calls());
    }

    @Test
    void GNR_07_S2_returnsTheWholeOutputOfANormalStop() {
        String whole = "S".repeat(4_000);
        FakeEngine.set("answer", answer(whole));
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200).body("text", equalTo(whole));
    }

    @Test
    void GNR_08_S1_refusesWithBusyWhenTheActiveSlotStaysTaken() throws InterruptedException {
        try (AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(5))) {
            refused(post(ATLAS, body("fiche", INSTRUCTION, TEXT)), 429, "BUSY").body("$", aMapWithSize(2));
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_08_S2_refusesAGenerationOnceTheSummariesUsedTheQuota() {
        String comete = "test-token-comete-test-token-comete";
        for (int i = 0; i < 2; i++) {
            given().auth().oauth2(comete).contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then().statusCode(200);
        }
        FakeEngine.reset();
        refused(post(comete, body("fiche", INSTRUCTION, TEXT)), 429, "QUOTA_EXHAUSTED").body("$", aMapWithSize(2));
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void GNR_08_S3_freesTheSlotOfAClientThatLeavesAndLogsTheCancellation() throws IOException, InterruptedException {
        FakeEngine.set("delay", "1400");
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.GenerationResource")) {
            RawConnection.leaveDuringInference(endpoint, PATH, ATLAS, body("fiche", INSTRUCTION, TEXT), FakeEngine::calls);
            long start = System.nanoTime();
            awaitIdle();
            assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() < 900, "slot held until the engine answered");
            assertEquals(List.of("generation client=atlas token=current usage=fiche outcome=CANCELLED"), await(log, 1));
        }
    }

    @Test
    void GNR_09_S1_S2_reportsAnEngineErrorThenATimeoutAfterOneCallEach() {
        FakeEngine.set("status", "500");
        refused(post(ATLAS, body("fiche", INSTRUCTION, TEXT)), 503, "UNAVAILABLE").body("$", aMapWithSize(2));
        assertEquals(1, FakeEngine.calls());
        FakeEngine.set("status", "200");
        FakeEngine.set("delay", "2500");
        refused(post(ATLAS, body("fiche", INSTRUCTION, TEXT)), 504, "TIMEOUT").body("$", aMapWithSize(2));
        assertEquals(2, FakeEngine.calls());
        assertEquals(0, gate.active());
    }

    @Test
    void GNR_09_S3_LOC_03_sendsNothingToAnEngineThatDoesNotStateItsCloudDisabled() {
        for (String status : FakeEngine.UNTRUSTED_STATES) {
            FakeEngine.set("cloud", status);
            refused(post(ATLAS, body("fiche", INSTRUCTION, TEXT)), 503, "UNAVAILABLE");
            assertEquals(0, gate.active());
        }
        assertEquals(0, FakeEngine.calls());
        assertEquals("", FakeEngine.get("body"));
        FakeEngine.set("cloud", FakeEngine.CLOUD_DISABLED);
        post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200);
        assertTrue(FakeEngine.get("body").contains("BALISE-TEXTE-42"));
    }

    @Test
    void GNR_10_S1_logsTheApplicationTheOperationTheOutcomeAndTheDurationsOnly() {
        List<String> lines = PromptStrategyContractTest.capture(() -> post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(200));
        assertEquals(1, lines.stream().filter(line -> line.matches(
                "generation client=atlas token=current usage=fiche outcome=OK queued_ms=\\d+ engine_ms=\\d+")).count(), lines.toString());
        assertNoMarker(String.join("\n", lines));
    }

    @Test
    void GNR_10_S2_keepsARefusedRequestOutOfTheLogAndOfTheAnswer() {
        List<String> answers = new ArrayList<>();
        String marked = "{\"type\":\"object\",\"BALISE-TEXTE\":1}";
        List<String> lines = PromptStrategyContractTest.capture(() -> {
            answers.add(post(ATLAS, body("large", INSTRUCTION, TEXT.repeat(1_400))).statusCode(413).extract().asString());
            answers.add(post(ATLAS, body("etroit", INSTRUCTION, TEXT.repeat(20))).statusCode(422).extract().asString());
            answers.add(post(ATLAS, raw("fiche", JSON.valueToTree(INSTRUCTION).toString(), JSON.valueToTree(TEXT).toString(), marked))
                    .statusCode(400).extract().asString());
            answers.add(post(ATLAS, "{\"usage\":\"fiche\",\"text\":\"BALISE-TEXTE-42").statusCode(400).extract().asString());
            answers.add(post(ATLAS, body("balise-texte-inconnue", INSTRUCTION, TEXT)).statusCode(403).extract().asString());
            answers.add(post("wrong-BALISE-TEXTE", body("fiche", INSTRUCTION, TEXT)).statusCode(401).extract().asString());
            FakeEngine.set("status", "500");
            answers.add(post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(503).extract().asString());
        });
        String log = String.join("\n", lines);
        assertTrue(log.contains("generation client=atlas token=current usage=- outcome=TOO_LARGE"), log);
        assertTrue(log.contains("generation client=atlas token=current usage=etroit outcome=CONTEXT_LIMIT"), log);
        assertTrue(log.contains("generation client=atlas token=current usage=- outcome=FORBIDDEN"), log);
        assertTrue(log.contains("generation client=unknown usage=- outcome=UNAUTHENTICATED"), log);
        assertNoMarker(log);
        assertFalse(log.toLowerCase(Locale.ROOT).contains("balise"), "a usage the server does not declare stays out of the log");
        answers.forEach(GenerationContractTest::assertNoMarker);
    }

    private static void assertNoMarker(String content) {
        MARKERS.forEach(marker -> assertFalse(content.contains(marker), marker));
    }

    /** Body of the last call the engine received. */
    private static JsonNode sent() throws IOException {
        return JSON.readTree(FakeEngine.get("body"));
    }

    private void awaitIdle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
    }

    /** Lines written once {@code count} of them are there. */
    private static List<String> await(LogCapture log, int count) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (log.lines().size() < count && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        return List.copyOf(log.lines());
    }

    /** Engine answer whose content is the given JSON string fragment. */
    private static String answer(String escaped) {
        return "{\"message\":{\"content\":\"" + escaped + "\"},\"done\":true,\"done_reason\":\"stop\"}";
    }

    /** Request body; a {@code null} instruction is left out. */
    private static String body(String usage, String instruction, String text) {
        return raw(usage, instruction == null ? null : JSON.valueToTree(instruction).toString(), JSON.valueToTree(text).toString(), null);
    }

    /** Request body from JSON fragments; a {@code null} fragment is left out. */
    private static String raw(String usage, String instruction, String text, String schema) {
        return "{\"usage\":" + JSON.valueToTree(usage) + (instruction == null ? "" : ",\"instruction\":" + instruction) + ",\"text\":" + text
                + (schema == null ? "" : ",\"responseSchema\":" + schema) + "}";
    }

    private static ValidatableResponse post(String token, String body) {
        return given().auth().oauth2(token).contentType("application/json").body(body).post(PATH).then();
    }

    private static ValidatableResponse refused(ValidatableResponse response, int status, String code) {
        return response.statusCode(status).body("code", equalTo(code)).body("requestId", notNullValue());
    }
}
