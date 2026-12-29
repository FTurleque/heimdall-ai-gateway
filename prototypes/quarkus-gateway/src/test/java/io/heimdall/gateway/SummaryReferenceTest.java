package io.heimdall.gateway;

import static io.restassured.RestAssured.given;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * PRS-06: the summary sends the engine the body recorded under {@code src/test/resources/reference/}. Objects are
 * compared field by field: the order of JSON keys carries no meaning for the engine, and the plain reference holds its
 * options in another order than the adapter. {@code OllamaAdapterTest} compares the bytes of a summary.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class SummaryReferenceTest {

    private static final String REFERENCE_TEXT = "Texte synthétique de référence. La ville fictive de Brumeval ouvre un jardin.";
    private static final String SCHEMA =
            "{\"type\":\"object\",\"properties\":{\"resume\":{\"type\":\"string\"}},\"required\":[\"resume\"]}";

    @BeforeEach
    void reset() {
        FakeEngine.reset();
    }

    @Test
    void thePlainSummaryKeepsItsReferenceBody() throws IOException {
        post("{\"text\":\"" + REFERENCE_TEXT + "\"}");
        ReferenceBodies.assertReceived("summary-body.json");
    }

    @Test
    void theStructuredSummaryKeepsItsReferenceBody() throws IOException {
        FakeEngine.set("answer", "{\"message\":{\"content\":\"{\\\"resume\\\":\\\"Un jardin.\\\"}\"},\"done\":true,"
                + "\"done_reason\":\"stop\"}");
        post("{\"text\":\"" + REFERENCE_TEXT + "\",\"responseSchema\":" + SCHEMA + "}");
        ReferenceBodies.assertReceived("summary-schema-body.json");
    }

    private static void post(String body) {
        given().header("Authorization", "Bearer test-token-argos-test-token-argos").contentType("application/json").body(body)
                .post("/v1/summaries").then().statusCode(200);
    }
}
