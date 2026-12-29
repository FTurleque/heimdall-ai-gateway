package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * PRS-06: the summary sends the engine the body recorded under {@code src/test/resources/reference/}. Objects are
 * compared field by field: the order of JSON keys carries no meaning for the engine.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class SummaryReferenceTest {

    private static final String REFERENCE_TEXT = "Texte synthétique de référence. La ville fictive de Brumeval ouvre un jardin.";
    private static final String SCHEMA =
            "{\"type\":\"object\",\"properties\":{\"resume\":{\"type\":\"string\"}},\"required\":[\"resume\"]}";
    private static final ObjectMapper JSON = new ObjectMapper();

    @BeforeEach
    void reset() {
        FakeEngine.reset();
    }

    @Test
    void thePlainSummaryKeepsItsReferenceBody() throws IOException {
        post("{\"text\":\"" + REFERENCE_TEXT + "\"}");
        assertMatchesReference("summary-body.json");
    }

    @Test
    void theStructuredSummaryKeepsItsReferenceBody() throws IOException {
        FakeEngine.set("answer", "{\"message\":{\"content\":\"{\\\"resume\\\":\\\"Un jardin.\\\"}\"},\"done\":true,"
                + "\"done_reason\":\"stop\"}");
        post("{\"text\":\"" + REFERENCE_TEXT + "\",\"responseSchema\":" + SCHEMA + "}");
        assertMatchesReference("summary-schema-body.json");
    }

    private static void post(String body) {
        given().header("Authorization", "Bearer test-token-argos-test-token-argos").contentType("application/json").body(body)
                .post("/v1/summaries").then().statusCode(200);
    }

    /** On a difference, writes the body received under {@code target/} so that a reviewer can compare both. */
    private static void assertMatchesReference(String name) throws IOException {
        String received = FakeEngine.get("body");
        Path reference = Path.of("src/test/resources/reference", name);
        JsonNode actual = JSON.readTree(received);
        if (!Files.exists(reference) || !JSON.readTree(Files.readString(reference, StandardCharsets.UTF_8)).equals(actual)) {
            Path written = Path.of("target", "reference-received", name);
            Files.createDirectories(written.getParent());
            Files.writeString(written, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(actual) + "\n",
                    StandardCharsets.UTF_8);
        }
        assertEquals(Files.exists(reference) ? JSON.readTree(Files.readString(reference, StandardCharsets.UTF_8)) : null,
                actual, "engine body of " + name + " (received copy under target/reference-received/)");
        assertEquals(1, FakeEngine.calls(), Map.of("name", name).toString());
    }
}
