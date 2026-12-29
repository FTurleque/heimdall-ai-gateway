package io.heimdall.gateway;

import static io.restassured.RestAssured.given;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * A generation sends the engine the body recorded under {@code src/test/resources/reference/}, in its three forms: a text,
 * a conversation and a stream. The order of the keys of a schema changes from one run to the next: a body that carries one
 * is compared field by field, any other byte by byte.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class GenerationReferenceTest {

    private static final String ATLAS = "test-token-atlas-test-token-atlas";
    private static final String BOREALIS = "test-token-borealis-test-token-borealis";
    private static final String TEXT = "\"text\":\"Texte synthétique de référence. La ville fictive de Brumeval ouvre un jardin.\"";
    private static final String TURNS = "\"messages\":[{\"role\":\"user\",\"content\":\"Que rapporte Brumeval ?\"},"
            + "{\"role\":\"assistant\",\"content\":\"Un jardin.\"},{\"role\":\"user\",\"content\":\"Où ouvre-t-il ?\"}]";
    private static final String INSTRUCTION = "\"instruction\":\"Consigne synthétique : réponds en une phrase.\"";
    private static final String SCHEMA = "\"responseSchema\":{\"type\":\"object\",\"properties\":{\"resume\":{\"type\":\"string\"}},"
            + "\"required\":[\"resume\"]}";

    @BeforeEach
    void idle() throws InterruptedException {
        FakeEngine.reset();
        // The warm-up takes the active slot: a request sent before its end could be refused.
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.reset();
    }

    @Test
    void aTextKeepsItsReferenceBody() throws IOException {
        post(ATLAS, "application/json", "{\"usage\":\"fiche\"," + INSTRUCTION + "," + TEXT + "}").statusCode(200);
        ReferenceBodies.assertReceivedExactly("generation-body.json");
    }

    @Test
    void aStructuredOutputKeepsItsReferenceBody() throws IOException {
        FakeEngine.set("answer", "{\"message\":{\"content\":\"{\\\"resume\\\":\\\"Un jardin.\\\"}\"},\"done\":true,\"done_reason\":\"stop\"}");
        post(ATLAS, "application/json", "{\"usage\":\"fiche\"," + INSTRUCTION + "," + TEXT + "," + SCHEMA + "}").statusCode(200);
        ReferenceBodies.assertReceived("generation-schema-body.json");
    }

    @Test
    void aConversationKeepsItsReferenceBody() throws IOException {
        post(ATLAS, "application/json", "{\"usage\":\"analyse\"," + INSTRUCTION + "," + TURNS + "}").statusCode(200);
        ReferenceBodies.assertReceivedExactly("generation-conversation-body.json");
    }

    @Test
    void aStreamKeepsItsReferenceBody() throws IOException {
        // Read to its end: the call is over when the last event comes.
        post(ATLAS, "text/event-stream", "{\"usage\":\"analyse\"," + INSTRUCTION + "," + TURNS + "}").statusCode(200).extract().asString();
        ReferenceBodies.assertReceivedExactly("generation-stream-body.json");
    }

    @Test
    void anEmbeddedProfileKeepsItsReferenceBody() throws IOException {
        post(BOREALIS, "application/json", "{\"usage\":\"integre\"," + TEXT + "}").statusCode(200);
        ReferenceBodies.assertReceivedExactly("generation-embedded-body.json");
    }

    private static ValidatableResponse post(String token, String accept, String body) {
        return given().header("Authorization", "Bearer " + token).contentType("application/json").accept(accept).body(body)
                .post("/v1/generations").then();
    }
}
