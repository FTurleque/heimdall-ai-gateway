package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Scenarios of DLG-01 to DLG-08 through the HTTP contract, on the simulated engine, but the departure of a client
 * (DLG-07-S2), which {@link StreamDepartureTest} holds. Instructions, messages and outputs are synthetic.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class InteractiveGenerationContractTest {

    private static final String PATH = "/v1/generations";
    private static final String ATLAS = "test-token-atlas";
    private static final String BOREALIS = "test-token-borealis";
    private static final String INSTRUCTION = "Consigne synthétique BALISE-CONSIGNE-17 : réponds en une phrase.";
    private static final String TEXT = "Le dossier BALISE-TEXTE-42 contient trois faits.";
    private static final List<String> TURNS = List.of("user", "Premier tour BALISE-TOUR-1.", "assistant", "Réponse BALISE-TOUR-2.", "user",
            "Troisième tour.", "assistant", "Quatrième tour.", "user", "Dernier tour BALISE-TOUR-5.");
    private static final List<String> MARKERS =
            List.of("BALISE-CONSIGNE", "BALISE-TEXTE", "BALISE-TOUR", "BALISE-SORTIE", "test-token", "Trois", "conservés");
    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{\"resume\":{\"type\":\"string\"}},\"required\":[\"resume\"]}";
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
    void DLG_01_S1_sendsFiveAlternateTurnsToTheEngineInTheirOrder() throws IOException {
        post(ATLAS, conversation("fiche", INSTRUCTION, TURNS)).statusCode(200).body("text", equalTo("Trois faits conservés."))
                .body("requestId", notNullValue()).body("$", aMapWithSize(2));
        assertEquals(1, FakeEngine.calls());
        JsonNode messages = sent().path("messages");
        assertEquals(6, messages.size());
        for (int turn = 0; turn < 5; turn++) {
            assertEquals(TURNS.get(2 * turn), messages.get(turn + 1).path("role").asText());
            assertEquals(TURNS.get(2 * turn + 1), messages.get(turn + 1).path("content").asText());
            assertEquals(2, messages.get(turn + 1).size());
        }
        assertFalse(sent().path("stream").asBoolean(true));
    }

    @Test
    void DLG_01_S2_S3_acceptsTwelveThousandCodePointsTogetherAndRefusesOneMore() {
        String emoji = Character.toString(0x1F600);
        post(ATLAS, conversation("large", "a".repeat(2_000), List.of("user", "b".repeat(4_000), "assistant", "c".repeat(3_000), "user",
                "d".repeat(3_000)))).statusCode(200);
        assertEquals(1, FakeEngine.calls());
        refused(post(ATLAS, conversation("large", "a".repeat(2_000), List.of("user", "b".repeat(4_000), "assistant", "c".repeat(3_000), "user",
                "d".repeat(3_001)))), 400, "INVALID_INPUT");
        refused(post(ATLAS, conversation("large", emoji.repeat(2_000), List.of("user", emoji.repeat(5_000), "user", emoji.repeat(5_001)))),
                400, "INVALID_INPUT");
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void DLG_01_S4_refusesAMalformedConversationWithoutInference() {
        List<String> malformed = new ArrayList<>(List.of("[]", turns(List.of("user", "Un", "assistant", "Deux")), turns(List.of("assistant", "Un")),
                turns(List.of("user", " ")), turns(List.of("user", "Un", "assistant", "\u00A0", "user", "Trois")), "null", "\"Un\"", "{}",
                "[\"Un\"]", "[null]", "[{\"role\":\"user\"}]", "[{\"content\":\"Un\"}]", "[{\"role\":\"user\",\"content\":1}]",
                "[{\"role\":1,\"content\":\"Un\"}]", "[{\"role\":\"user\",\"content\":\"Un\",\"images\":[]}]",
                "[{\"role\":\"user\",\"content\":\"Un\",\"name\":\"autre\"}]"));
        for (String messages : malformed) {
            refused(post(ATLAS, "{\"usage\":\"fiche\",\"instruction\":\"a\",\"messages\":" + messages + "}"), 400, "INVALID_INPUT");
        }
        refused(post(ATLAS, "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":\"b\",\"messages\":" + turns(List.of("user", "Un")) + "}"),
                400, "INVALID_INPUT");
        refused(post(ATLAS, "{\"usage\":\"fiche\",\"instruction\":\"a\"}"), 400, "INVALID_INPUT");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void PID_05_S1_S2_S3_namesTheProfileOfAStreamAndOfNoRefusal() throws InterruptedException {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.GenerationResource")) {
            SseClient.Reply served = SseClient.post(endpoint, BOREALIS, conversation("integre", null, TURNS));
            assertEquals("done", served.last().name());
            assertEquals("essai-generation@0.1.0", served.profile());
            assertEquals("", SseClient.post(endpoint, ATLAS, conversation("fiche", INSTRUCTION, TURNS)).profile());
            FakeEngine.set("runtime.digest", FakeEngine.OTHER_DIGEST);
            SseClient.Reply refusal = SseClient.post(endpoint, BOREALIS, conversation("integre", null, TURNS));
            assertRefused(refusal, 503, "UNAVAILABLE");
            assertEquals("", refusal.profile());
            assertEquals(2, FakeEngine.calls(), "the refused stream reached no inference");
            String line = log.lines().getFirst();
            assertTrue(line.startsWith("generation client=borealis token=current usage=integre profile=essai-generation version=0.1.0 outcome=OK "), line);
        }
    }

    @Test
    void GNR_06_S2_refusesAConversationBeyondTheContextWithoutInferenceNorExcerpt() {
        String conversation = conversation("etroit", INSTRUCTION, List.of("user", TEXT.repeat(10), "assistant", TEXT.repeat(5), "user", TEXT.repeat(5)));
        String refusal = refused(post(ATLAS, conversation), 422, "CONTEXT_LIMIT").extract().asString();
        assertNoMarker(refusal);
        assertRefused(SseClient.post(endpoint, ATLAS, conversation), 422, "CONTEXT_LIMIT");
        assertEquals(0, FakeEngine.calls());
        // Each turn alone fits: nothing was dropped to make room.
        post(ATLAS, conversation("etroit", INSTRUCTION, List.of("user", TEXT.repeat(5)))).statusCode(200);
    }

    @Test
    void DLG_02_S1_refusesASystemOrToolMessageWithoutInference() {
        for (String role : List.of("system", "tool", "developer", "User")) {
            refused(post(ATLAS, conversation("fiche", INSTRUCTION, List.of(role, "Autre consigne.", "user", "Un"))), 400, "INVALID_INPUT");
            refused(post(BOREALIS, conversation("integre", null, List.of(role, "Autre consigne.", "user", "Un"))), 400, "INVALID_INPUT");
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void DLG_02_S2_sendsTheInstructionAsTheOnlySystemMessage() throws IOException {
        post(ATLAS, conversation("fiche", INSTRUCTION, TURNS)).statusCode(200);
        JsonNode messages = sent().path("messages");
        assertEquals("system", messages.get(0).path("role").asText());
        assertEquals(INSTRUCTION, messages.get(0).path("content").asText());
        int system = 0;
        for (JsonNode message : messages) {
            system += "system".equals(message.path("role").asText()) ? 1 : 0;
        }
        assertEquals(1, system);
        assertFalse(sent().has("system"));
        post(BOREALIS, conversation("integre", null, TURNS)).statusCode(200);
        assertEquals(5, sent().path("messages").size());
        assertFalse(FakeEngine.get("body").contains("\"system\""), "an EMBEDDED route sends no system message");
    }

    @Test
    void DLG_03_S1_keepsNothingOfAConversationForTheNextRequest() throws IOException {
        post(ATLAS, conversation("fiche", INSTRUCTION, TURNS)).statusCode(200);
        assertEquals(3, SseClient.post(endpoint, ATLAS, conversation("fiche", INSTRUCTION, TURNS)).fragments().size());
        post(ATLAS, conversation("fiche", "Autre consigne.", List.of("user", "Message seul."))).statusCode(200);
        JsonNode messages = sent().path("messages");
        assertEquals(2, messages.size());
        assertEquals("Autre consigne.", messages.get(0).path("content").asText());
        assertEquals("Message seul.", messages.get(1).path("content").asText());
        assertFalse(FakeEngine.get("body").contains("BALISE"), "nothing of the earlier requests reaches the engine");
        assertEquals(3, FakeEngine.calls());
    }

    @Test
    void DLG_04_S1_sendsTheFragmentsInOrderThenOneEventOfCompletion() throws IOException {
        SseClient.Reply reply = SseClient.post(endpoint, ATLAS, conversation("fiche", INSTRUCTION, TURNS));
        assertEquals(200, reply.status());
        assertTrue(reply.contentType().startsWith(SseClient.EVENT_STREAM), reply.contentType());
        assertEquals(List.of("fragment", "fragment", "fragment", "done"), reply.names());
        assertEquals(List.of("Trois ", "faits ", "conservés."), reply.fragments());
        reply.events().stream().limit(3).forEach(event -> assertEquals(1, event.data().size()));
        assertEquals(1, reply.last().data().size());
        UUID.fromString(reply.last().data().path("requestId").asText());
        assertEquals(1, FakeEngine.calls());
        assertTrue(sent().path("stream").asBoolean(false));
        assertEquals(6, sent().path("messages").size());
        assertEquals(300, sent().path("options").path("num_predict").asInt());
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_04_S1_streamsATextAloneAndTheOutputOfAnEmbeddedRoute() throws IOException {
        assertEquals(List.of("fragment", "fragment", "fragment", "done"), SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)).names());
        assertEquals(TEXT, sent().path("messages").get(1).path("content").asText());
        assertEquals(List.of("fragment", "fragment", "fragment", "done"), SseClient.post(endpoint, BOREALIS, body("integre", null, TEXT)).names());
        assertFalse(sent().has("options"));
        assertEquals(1, sent().path("messages").size());
    }

    @Test
    void DLG_04_relaysAFragmentWhileTheEngineStillGenerates() {
        FakeEngine.set("stream.hold", "1");
        try (SseClient.Open stream = SseClient.open(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT))) {
            SseClient.Event first = stream.next();
            assertEquals("fragment", first.name());
            assertEquals("Trois ", first.data().path("text").asText());
            assertEquals(1, gate.active(), "the slot is held while the stream is open");
            FakeEngine.set("stream.hold", "0");
            assertEquals("fragment", stream.next().name());
            assertEquals("fragment", stream.next().name());
            assertEquals("done", stream.next().name());
            assertNull(stream.next());
        } finally {
            FakeEngine.set("stream.hold", "0");
        }
    }

    @Test
    void DLG_04_S2_endsAnOutputCutAtTheBoundWithAnErrorAndNoCompletion() {
        FakeEngine.set("stream.answer", String.join("\n", FakeEngine.fragment("Trois "), FakeEngine.fragment("faits"), FakeEngine.end("length")));
        SseClient.Reply reply = SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT));
        assertEquals(List.of("fragment", "fragment", "error"), reply.names());
        assertFailure(reply.last(), "BAD_RESPONSE");
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void DLG_04_S3_endsAStreamTheEngineBreaksWithAnErrorWithoutRetry() throws InterruptedException {
        FakeEngine.set("stream.break", "1");
        FakeEngine.set("stream.hold", "1");
        try (SseClient.Open stream = SseClient.open(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT))) {
            assertEquals("fragment", stream.next().name());
            FakeEngine.set("stream.hold", "0");
            assertFailure(stream.next(), "UNAVAILABLE");
            assertNull(stream.next());
        } finally {
            FakeEngine.set("stream.hold", "0");
        }
        assertEquals(1, FakeEngine.calls());
        awaitIdle();
        FakeEngine.set("stream.break", "0");
        assertEquals(List.of("fragment", "fragment", "fragment", "done"), SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)).names());
    }

    @Test
    void DLG_04_endsWithOneErrorWhateverTheEngineSendsAfterAFragment() {
        String first = FakeEngine.fragment("Trois ");
        for (String[] answer : new String[][] {
            {first + "\nnot json", "BAD_RESPONSE"}, {first + "\n[]", "BAD_RESPONSE"}, {first + "\n" + FakeEngine.end("autre"), "BAD_RESPONSE"},
            {first + "\n" + FakeEngine.fragment("T".repeat(4_000)) + "\n" + FakeEngine.end("stop"), "BAD_RESPONSE"},
            {FakeEngine.fragment(" ") + "\n" + FakeEngine.end("stop"), "BAD_RESPONSE"},
            {first + "\n{\"error\":\"panne BALISE-SORTIE\"}", "UNAVAILABLE"}, {first, "UNAVAILABLE"}}) {
            FakeEngine.set("stream.answer", answer[0]);
            SseClient.Reply reply = SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT));
            assertEquals("error", reply.names().getLast(), answer[0]);
            assertEquals(1, reply.names().stream().filter(name -> !"fragment".equals(name)).count(), answer[0]);
            assertFailure(reply.last(), answer[1]);
            assertNoMarker(reply.last().data().toString());
        }
        assertEquals(0, gate.active() + gate.queued());
    }

    @Test
    void DLG_04_keepsTheWholeAnswerForAClientThatAsksForNoEvents() throws IOException, InterruptedException {
        for (String accept : List.of("application/json", "*/*", "application/json, text/event-stream;q=0.1")) {
            given().auth().oauth2(ATLAS).contentType("application/json").accept(accept).body(body("fiche", INSTRUCTION, TEXT)).post(PATH)
                    .then().statusCode(200).contentType("application/json").body("text", equalTo("Trois faits conservés."));
            assertTrue(FakeEngine.get("body").contains("\"stream\":false"), accept);
        }
        // This client sends no Accept header at all.
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> whole = client.send(HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json").header("Authorization", "Bearer " + ATLAS)
                    .POST(HttpRequest.BodyPublishers.ofString(body("fiche", INSTRUCTION, TEXT))).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, whole.statusCode());
            assertEquals("Trois faits conservés.", JSON.readTree(whole.body()).path("text").asText());
        }
    }

    @Test
    void DLG_05_S1_answersARefusedRequestForEventsAsTheSameRequestWithoutEvents() throws InterruptedException {
        String comete = "test-token-comete";
        // Two admitted requests use the quota of this application, whichever test class sends them first.
        for (int i = 0; i < 2; i++) {
            given().auth().oauth2(comete).contentType("application/json").body("{\"text\":\"a\"}").post("/v1/summaries").then()
                    .statusCode(anyOf(equalTo(200), equalTo(429)));
        }
        FakeEngine.reset();
        List<String[]> refusals = List.of(new String[] {"wrong", body("fiche", INSTRUCTION, TEXT), "401", "UNAUTHENTICATED"},
                new String[] {"test-token-minos", body("fiche", INSTRUCTION, TEXT), "403", "FORBIDDEN"},
                new String[] {ATLAS, body("inconnu", INSTRUCTION, TEXT), "403", "FORBIDDEN"},
                new String[] {ATLAS, body("large", "a".repeat(2_000), "b".repeat(10_001)), "400", "INVALID_INPUT"},
                new String[] {ATLAS, body("fiche", null, TEXT), "400", "INVALID_INPUT"},
                new String[] {ATLAS, "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":\"b\",\"stream\":true}", "400", "INVALID_INPUT"},
                new String[] {ATLAS, body("etroit", INSTRUCTION, TEXT.repeat(20)), "422", "CONTEXT_LIMIT"},
                new String[] {ATLAS, body("large", INSTRUCTION, TEXT.repeat(1_400)), "413", "TOO_LARGE"},
                new String[] {comete, body("fiche", INSTRUCTION, TEXT), "429", "QUOTA_EXHAUSTED"});
        for (String[] refusal : refusals) {
            assertRefused(SseClient.post(endpoint, refusal[0], refusal[1]), Integer.parseInt(refusal[2]), refusal[3]);
            post(refusal[0], refusal[1]).statusCode(Integer.parseInt(refusal[2])).body("code", equalTo(refusal[3]));
        }
        try (AdmissionGate.Permit running = gate.acquire(Duration.ofSeconds(5))) {
            assertRefused(SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)), 429, "BUSY");
        }
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void DLG_05_answersAFailureBeforeTheFirstFragmentAsAnOrdinaryAnswer() {
        assertRefused(SseClient.post(endpoint, ATLAS, body("absent", INSTRUCTION, TEXT)), 503, "UNAVAILABLE");
        FakeEngine.set("cloud", "{}");
        assertRefused(SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)), 503, "UNAVAILABLE");
        assertEquals(0, FakeEngine.calls());
        FakeEngine.set("cloud", FakeEngine.CLOUD_DISABLED);
        FakeEngine.set("status", "500");
        assertRefused(SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)), 503, "UNAVAILABLE");
        FakeEngine.set("status", "200");
        FakeEngine.set("stream.answer", "not json");
        assertRefused(SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)), 502, "BAD_RESPONSE");
        FakeEngine.set("stream.answer", FakeEngine.STREAMED);
        FakeEngine.set("delay", "2500");
        assertRefused(SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)), 504, "TIMEOUT");
        assertEquals(3, FakeEngine.calls());
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_05_answersAnOutputCutBeforeAnyFragmentAsAnOrdinaryAnswer() {
        FakeEngine.set("stream.answer", FakeEngine.end("length"));
        assertRefused(SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT)), 502, "BAD_RESPONSE");
        assertEquals(1, FakeEngine.calls());
        assertEquals(0, gate.active());
    }

    @Test
    void DLG_04_boundsAStreamedOutputAsTheWholeAnswerWithoutItsEdgeBlanks() {
        String edge = " \n";
        String half = "T".repeat(2_000);
        String atTheBound = half + " " + "T".repeat(1_999);
        for (String[] output : new String[][] {{atTheBound, "200", "done"}, {atTheBound + "T", "502", "error"}}) {
            FakeEngine.set("answer", "{\"message\":{\"content\":" + JSON.valueToTree(edge + output[0] + edge)
                    + "},\"done\":true,\"done_reason\":\"stop\"}");
            post(ATLAS, body("fiche", INSTRUCTION, TEXT)).statusCode(Integer.parseInt(output[1]));
            // The same output in pieces: blanks before it, inside it, after it, and alone in a line.
            FakeEngine.set("stream.answer", String.join("\n", FakeEngine.fragment(edge), FakeEngine.fragment(edge + half),
                    FakeEngine.fragment(" "), FakeEngine.fragment(output[0].substring(half.length() + 1) + edge), FakeEngine.fragment(edge),
                    FakeEngine.end("stop")));
            SseClient.Reply reply = SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT));
            assertEquals(output[2], reply.names().getLast(), output[1]);
        }
    }

    @Test
    void DLG_06_S1_refusesEventsForASchemaWithoutInference() {
        assertRefused(SseClient.post(endpoint, ATLAS, raw("fiche", "\"a\"", "\"b\"", SCHEMA)), 400, "INVALID_INPUT");
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void DLG_06_S2_servesTheSameRequestWithoutEvents() {
        FakeEngine.set("answer", "{\"message\":{\"content\":\"{\\\"resume\\\":\\\"Texte.\\\"}\"},\"done\":true,\"done_reason\":\"stop\"}");
        post(ATLAS, raw("fiche", "\"a\"", "\"b\"", SCHEMA)).statusCode(200).body("output.resume", equalTo("Texte."));
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void DLG_07_S1_endsAStreamAtTheDeadlineWithATimeoutAndFreesTheSlot() throws InterruptedException {
        FakeEngine.set("stream.delay", "700");
        SseClient.Reply reply = SseClient.post(endpoint, ATLAS, body("fiche", INSTRUCTION, TEXT));
        assertEquals("error", reply.names().getLast());
        assertFalse(reply.names().contains("done"));
        assertTrue(reply.names().size() >= 2, "a fragment precedes the deadline");
        assertFailure(reply.last(), "TIMEOUT");
        awaitIdle();
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void DLG_08_S1_logsTheApplicationTheUsageTheOutcomeTheDurationsAndTheFragmentCountOnly() {
        FakeEngine.set("stream.answer", String.join("\n", FakeEngine.fragment("Sortie BALISE-SORTIE-9 "), FakeEngine.fragment("en deux temps."),
                FakeEngine.end("stop")));
        List<String> lines = PromptStrategyContractTest.capture(() -> assertEquals(List.of("fragment", "fragment", "done"),
                SseClient.post(endpoint, ATLAS, conversation("fiche", INSTRUCTION, TURNS)).names()));
        assertEquals(1, lines.stream().filter(line -> line.matches(
                "generation client=atlas token=current usage=fiche outcome=OK queued_ms=\\d+ engine_ms=\\d+ first_fragment_ms=\\d+ fragments=2")).count(),
                lines.toString());
        assertNoMarker(String.join("\n", lines));
    }

    @Test
    void DLG_08_S2_keepsAStreamInErrorOutOfTheLogAndOfItsFinalEvent() {
        FakeEngine.set("stream.answer", String.join("\n", FakeEngine.fragment("Sortie BALISE-SORTIE-9 "), FakeEngine.end("length")));
        List<SseClient.Reply> replies = new ArrayList<>();
        List<String> lines = PromptStrategyContractTest.capture(
                () -> replies.add(SseClient.post(endpoint, ATLAS, conversation("fiche", INSTRUCTION, TURNS))));
        SseClient.Event last = replies.getFirst().last();
        assertFailure(last, "BAD_RESPONSE");
        assertNoMarker(last.data().toString());
        assertEquals(1, lines.stream().filter(line -> line.matches(
                "generation client=atlas token=current usage=fiche outcome=BAD_RESPONSE first_fragment_ms=\\d+ total_ms=\\d+ fragments=1")).count(),
                lines.toString());
        assertNoMarker(String.join("\n", lines));
    }

    /** An ordinary answer: the status and the code of the contract in JSON, and no event. */
    private static void assertRefused(SseClient.Reply reply, int status, String code) {
        assertEquals(status, reply.status(), reply.body());
        assertTrue(reply.contentType().startsWith("application/json"), reply.contentType());
        assertEquals(code, reply.json().path("code").asText());
        UUID.fromString(reply.json().path("requestId").asText());
        assertEquals(2, reply.json().size());
        assertFalse(reply.body().contains("event:"), reply.body());
    }

    /** A final event of error: a request identifier and a code, nothing else. */
    private static void assertFailure(SseClient.Event event, String code) {
        assertEquals("error", event.name());
        assertEquals(code, event.data().path("code").asText());
        UUID.fromString(event.data().path("requestId").asText());
        assertEquals(2, event.data().size());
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

    /** JSON array of messages from roles and contents given in turn. */
    private static String turns(List<String> rolesAndContents) {
        StringBuilder messages = new StringBuilder("[");
        for (int index = 0; index < rolesAndContents.size(); index += 2) {
            messages.append(index == 0 ? "" : ",").append("{\"role\":").append(JSON.valueToTree(rolesAndContents.get(index)).toString())
                    .append(",\"content\":").append(JSON.valueToTree(rolesAndContents.get(index + 1)).toString()).append('}');
        }
        return messages.append(']').toString();
    }

    /** Request body that carries a conversation; a {@code null} instruction is left out. */
    private static String conversation(String usage, String instruction, List<String> rolesAndContents) {
        return "{\"usage\":" + JSON.valueToTree(usage) + (instruction == null ? "" : ",\"instruction\":" + JSON.valueToTree(instruction))
                + ",\"messages\":" + turns(rolesAndContents) + "}";
    }

    /** Request body that carries a text; a {@code null} instruction is left out. */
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
