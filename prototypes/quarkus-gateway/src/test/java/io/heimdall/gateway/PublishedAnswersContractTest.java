package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The contract declares {@code Server-Timing} on the answers that carry it, and on no other. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class PublishedAnswersContractTest {

    static final String GENERATION = "{\"usage\":\"fiche\",\"instruction\":\"Consigne.\",\"text\":\"Texte.\"}";
    static final String VECTORS = "{\"texts\":[\"Texte.\"]}";
    static final String SUMMARY = "{\"text\":\"Texte.\"}";
    private static final String TIMING = "Server-Timing";

    @BeforeEach
    void resetOnceTheModelIsWarm() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
    }

    static JsonNode contract() throws IOException {
        return new YAMLMapper().readTree(Path.of("..", "..", "docs", "api", "heimdall.yaml").toFile());
    }

    static JsonNode responses(JsonNode contract, String path) {
        return contract.path("paths").path(path).path("post").path("responses");
    }

    static Response post(String path, String token, String body, String accept) {
        return given().auth().oauth2(token).contentType("application/json").accept(accept).body(body).post(path);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "/v1/summaries|test-token-argos-test-token-argos|" + SUMMARY,
        "/v1/vectors|test-token-minos-test-token-minos|" + VECTORS,
        "/v1/generations|test-token-atlas-test-token-atlas|" + GENERATION
    })
    void aWholeAnswerCarriesTheTimingTheContractDeclares(String path, String token, String body) throws IOException {
        JsonNode contract = contract();
        assertEquals("#/components/headers/ServerTiming", responses(contract, path).at("/200/headers/Server-Timing/$ref").asText());
        String published = contract.at("/components/headers/ServerTiming/schema/pattern").asText();
        String timing = post(path, token, body, "application/json").then().statusCode(200).extract().header(TIMING);
        assertTrue(!published.isEmpty() && timing.matches(published), timing);
        given().contentType("application/json").body(body).post(path).then().statusCode(401).header(TIMING, nullValue());
    }

    @Test
    void noOtherAnswerDeclaresTheTiming() throws IOException {
        JsonNode contract = contract();
        Set<String> declaring = new TreeSet<>();
        contract.path("paths").fields().forEachRemaining(path -> path.getValue().fields().forEachRemaining(operation ->
                operation.getValue().path("responses").fields().forEachRemaining(answer -> {
                    JsonNode reference = answer.getValue().path("$ref");
                    JsonNode declared = reference.isTextual() ? contract.at(reference.asText().substring(1)) : answer.getValue();
                    declared.path("headers").fieldNames().forEachRemaining(header -> {
                        if (header.equalsIgnoreCase(TIMING)) {
                            declaring.add(operation.getKey() + " " + path.getKey() + " " + answer.getKey());
                        }
                    });
                })));
        assertEquals(Set.of("post /v1/summaries 200", "post /v1/vectors 200", "post /v1/generations 200"), declaring);
    }

    @Test
    void aStreamCarriesNoTiming() {
        post("/v1/generations", "test-token-atlas-test-token-atlas", GENERATION, "text/event-stream").then().statusCode(200)
                .header(TIMING, nullValue());
    }
}
