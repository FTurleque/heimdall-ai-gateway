package io.heimdall.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What leaves the application: where it goes, what it holds, and what the client never shows. */
@Timeout(60)
class RequestTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String TOKEN = "jeton-fictif-essai-jeton-fictif-essai";
    private static final UUID ID = UUID.fromString("7c1d36d9-089b-469d-836c-443cb22a8cdc");

    private TrialGateway gateway;

    @BeforeEach
    void start() throws IOException {
        gateway = new TrialGateway();
    }

    @AfterEach
    void stop() throws IOException {
        gateway.close();
    }

    /** Only the request counts here: the gateway closes the connection instead of an answer. */
    private TrialGateway.Received sent(Send call) {
        int before = gateway.requests().size();
        assertThrows(UnknownOutcome.class, () -> call.with(gateway.client().build()));
        return gateway.requests().get(before);
    }

    private interface Send {
        void with(HeimdallClient client) throws InterruptedException;
    }

    @Test
    void writesEachRequestAsTheContractDescribesIt() throws IOException {
        JsonNode schema = JSON.readTree("{\"type\":\"object\"}");
        GenerationRequest text = GenerationRequest.ofText("fiche", "Texte.");
        GenerationRequest conversation = GenerationRequest.ofConversation("fiche", List.of(ConversationMessage.user("Un."),
                ConversationMessage.assistant("Deux."), ConversationMessage.user("Trois."))).withInstruction("Consigne.");
        assertPost("/v1/summaries", "{\"text\":\"Été.\"}", sent(client -> client.summarize("Été.")));
        assertPost("/v1/summaries", "{\"text\":\"T\",\"responseSchema\":{\"type\":\"object\"}}", sent(client -> client.summarize("T", schema)));
        assertPost("/v1/generations", "{\"usage\":\"fiche\",\"text\":\"Texte.\"}", sent(client -> client.generate(text)));
        assertPost("/v1/generations", "{\"usage\":\"fiche\",\"text\":\"Texte.\",\"responseSchema\":{\"type\":\"object\"}}",
                sent(client -> client.generate(text, schema)));
        assertPost("/v1/generations", "{\"usage\":\"fiche\",\"instruction\":\"Consigne.\",\"messages\":[{\"role\":\"user\",\"content\":\"Un.\"},"
                + "{\"role\":\"assistant\",\"content\":\"Deux.\"},{\"role\":\"user\",\"content\":\"Trois.\"}]}", sent(client -> client.generate(conversation)));
    }

    /** Half of a pair has no UTF-8 form: it leaves as an escape, never as another character. */
    @Test
    void doesNotAlterATextCutInsideACharacter() {
        assertEquals("{\"text\":\"a\\uD83D\"}", sent(client -> client.summarize("a\uD83D")).body());
    }

    private static void assertPost(String path, String body, TrialGateway.Received request) {
        assertEquals("POST " + path, request.method() + " " + request.path());
        assertEquals(body, request.body());
        assertEquals("application/json", request.headers().get("content-type"));
        assertEquals("application/json", request.headers().get("accept"));
        assertEquals("Bearer " + TOKEN, request.headers().get("authorization"));
    }

    @Test
    void readsTheStatesWithoutTheTokenAndTheCountersWithIt() {
        TrialGateway.Received states = sent(HeimdallClient::readiness);
        assertEquals("GET /health/ready", states.method() + " " + states.path());
        assertFalse(states.headers().containsKey("authorization"));
        TrialGateway.Received metrics = sent(HeimdallClient::metrics);
        assertEquals("GET /v1/metrics", metrics.method() + " " + metrics.path());
        assertEquals("Bearer " + TOKEN, metrics.headers().get("authorization"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:8085", "http://LOCALHOST", "http://127.0.0.1:8085/", "http://127.1.2.3", "http://[::1]:8085",
            "https://localhost", "http://localhost:65535"})
    void acceptsLoopbackWithoutMore(String address) {
        assertDoesNotThrow(() -> HeimdallClient.builder(TOKEN).address(URI.create(address)).build());
    }

    @Test
    void aimsAtTheLocalGatewayByDefault() {
        assertEquals(URI.create("http://127.0.0.1:8085"), GatewayAddress.LOCAL);
        assertDoesNotThrow(() -> HeimdallClient.builder(TOKEN).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://heimdall:8085", "https://passerelle.example.invalid", "http://192.168.1.4:8085", "http://localhost.example.invalid",
            "http://127.0.0.1.example.invalid"})
    void refusesAnotherHostUntilTheApplicationNamesIt(String address) {
        URI uri = URI.create(address);
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> HeimdallClient.builder(TOKEN).address(uri).allowHost("autre").build());
        assertFalse(refusal.getMessage().contains(uri.getHost()));
        assertDoesNotThrow(() -> HeimdallClient.builder(TOKEN).address(uri).allowHost(uri.getHost().toUpperCase(java.util.Locale.ROOT)).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://localhost", "localhost:8085", "//localhost", "http://jeton-fictif@localhost", "http://localhost?x=1", "http://localhost#x",
            "http://localhost/v1", "http://localhost:0", "http://localhost:65536", "http://127.999.1.1.1:8085", "mailto:essai"})
    void refusesAnAddressThatIsNotPlain(String address) {
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> HeimdallClient.builder(TOKEN).address(URI.create(address)).build());
        assertFalse(refusal.getMessage().contains("jeton-fictif"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "jeton fictif", "jeton-fictif\n", "jeton-fictif\r\nX: y", "jeton-é"})
    void refusesATokenAHeaderCannotCarryWithoutShowingIt(String token) {
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> HeimdallClient.builder(token));
        assertFalse(refusal.getMessage().contains("jeton"));
        assertNull(refusal.getCause());
    }

    @Test
    void refusesSettingsWithoutMeaning() {
        HeimdallClient.Builder builder = HeimdallClient.builder(TOKEN);
        for (Duration duration : List.of(Duration.ZERO, Duration.ofSeconds(-1), Duration.ofDays(1).plusNanos(1))) {
            assertThrows(IllegalArgumentException.class, () -> builder.deadline(duration));
            assertThrows(IllegalArgumentException.class, () -> builder.usageDeadline("fiche", duration));
            assertThrows(IllegalArgumentException.class, () -> builder.margin(duration));
            assertThrows(IllegalArgumentException.class, () -> builder.connectTimeout(duration));
        }
        assertThrows(IllegalArgumentException.class, () -> builder.maxAnswerBytes(0));
        assertDoesNotThrow(() -> builder.deadline(Duration.ofDays(1)).maxAnswerBytes(1).connectTimeout(Duration.ofNanos(1)).build());
    }

    @Test
    void refusesASchemaThatIsNotJsonWithoutShowingTheRequest() {
        JsonNode schema = JSON.createObjectNode().putPOJO("x", new Object());
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> gateway.client().build().summarize("BALISE", schema));
        assertFalse(refusal.getMessage().contains("BALISE"));
        assertNull(refusal.getCause());
        assertEquals(List.of(), gateway.requests());
    }

    /** An application writes these objects in its journal without a thought. */
    @Test
    void showsNeitherTokenNorTextNorVector() {
        String text = "BALISE";
        GenerationRequest request = GenerationRequest.ofConversation("fiche", List.of(ConversationMessage.user(text))).withInstruction(text);
        VectorSignature signature = new VectorSignature("sha256:" + "a".repeat(64), 1, "m", 1, "l2", "raw-1", "ollama/0.32.0");
        Map<Object, String> shown = Map.of(new TextAnswer(ID, text, Optional.of("p@1")), "TextAnswer[requestId=" + ID + ", profile=p@1]",
                new StructuredAnswer(ID, JSON.createObjectNode().put("resume", text), Optional.empty()),
                "StructuredAnswer[requestId=" + ID + ", profile=-]", request, "GenerationRequest[usage=fiche]",
                ConversationMessage.user(text), "ConversationMessage[role=USER]",
                new Vectors(ID, signature, List.of(new double[] {0.123456})),
                "Vectors[requestId=" + ID + ", signature=" + signature.id() + ", size=1]",
                ExpectedSpace.firstReading(), "ExpectedSpace[first reading]",
                ExpectedSpace.known(signature.id()), "ExpectedSpace[" + signature.id() + "]");
        shown.forEach((object, expected) -> assertEquals(expected, object.toString()));
        HeimdallClient.Builder builder = HeimdallClient.builder(TOKEN);
        assertTrue(!builder.toString().contains(TOKEN) && !builder.build().toString().contains(TOKEN));
    }

    /** Neither a message, nor a cause, nor a suppressed exception. */
    @Test
    void attachesNoCauseToAFailure() {
        gateway.then(TrialGateway.json(200, "BALISE")).then(TrialGateway.DROP);
        HeimdallClient client = gateway.client().build();
        for (Class<? extends HeimdallException> kind : List.of(UnexpectedAnswer.class, UnknownOutcome.class)) {
            HeimdallException failure = assertThrows(kind, () -> client.summarize("BALISE"));
            assertNull(failure.getCause());
            assertEquals(0, failure.getSuppressed().length);
            assertFalse(failure.toString().contains("BALISE") || failure.toString().contains(TOKEN));
        }
    }
}
