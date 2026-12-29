package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Scenarios of CHM-01 and CHM-02 through the HTTP contract, for each operation, on the simulated engine. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class ModelLoadingContractTest {

    private static final String NOTHING = "{\"models\":[{\"name\":\"other\"}]}";

    /** Request of each operation, with what the engine must read in the load. */
    enum Operation {
        SUMMARY("summary", "/v1/summaries", "test-token-argos-test-token-argos", "{\"text\":\"Un texte synthétique.\"}", "approved-model", "\"num_ctx\":8192"),
        VECTORS("vectors", "/v1/vectors", "test-token-minos-test-token-minos", "{\"texts\":[\"Un texte synthétique.\"]}", "approved-embed:latest", "\"input\":[]"),
        GENERATION("generation", "/v1/generations", "test-token-atlas-test-token-atlas",
                "{\"usage\":\"analyse\",\"instruction\":\"Consigne.\",\"text\":\"Un texte.\"}", "modele-analyse", "\"num_ctx\":4096"),
        STREAM("generation", "/v1/generations", "test-token-atlas-test-token-atlas",
                "{\"usage\":\"analyse\",\"instruction\":\"Consigne.\",\"text\":\"Un texte.\"}", "modele-analyse", "\"num_ctx\":4096");

        private final String logged;
        private final String path;
        private final String token;
        private final String body;
        private final String model;
        private final String option;

        Operation(String logged, String path, String token, String body, String model, String option) {
            this.logged = logged;
            this.path = path;
            this.token = token;
            this.body = body;
            this.model = model;
            this.option = option;
        }

        ValidatableResponse send() {
            return given().auth().oauth2(token).contentType("application/json")
                    .accept(this == STREAM ? "text/event-stream" : "application/json").body(body).post(path).then();
        }

        int loads() {
            return this == VECTORS ? Integer.parseInt(FakeEngine.get("vector.loads")) : FakeEngine.loads();
        }

        /** Another application than the one of this operation. */
        Operation other() {
            return this == VECTORS ? SUMMARY : VECTORS;
        }
    }

    @Inject
    AdmissionGate gate;

    @BeforeEach
    void coldEngine() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.set("loaded", NOTHING);
        awaitIdle();
        FakeEngine.reset();
        FakeEngine.set("loaded", NOTHING);
    }

    @AfterEach
    void release() throws InterruptedException {
        FakeEngine.set("load.hold", "0");
        awaitIdle();
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void CHM_01_S1_S2_CHM_02_S1_aLongLoadEndsInTimeoutThenServesTheNextRequest(Operation operation) throws InterruptedException {
        FakeEngine.set("load.hold", "1");
        operation.send().statusCode(504).contentType("application/json").body("code", equalTo("TIMEOUT"));
        operation.other().send().statusCode(429).body("code", equalTo("BUSY"));
        assertEquals(1, operation.loads());
        assertEquals(0, operation.other().loads());
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
        String load = FakeEngine.get("load");
        assertTrue(load.contains("\"" + operation.model + "\"") && load.contains(operation.option), load);
        assertTrue(!load.contains("texte") && !load.contains("Consigne"), "a load sends no content");
        List<String> lines = PromptStrategyContractTest.capture(() -> {
            FakeEngine.set("load.hold", "0");
            awaitIdleUnchecked();
        });
        assertEquals(1, lines.stream().filter(line -> line.startsWith("model load operation=" + operation.logged + " outcome=LOADED durationMs="))
                .count(), lines.toString());
        operation.send().statusCode(200);
        assertEquals(1, operation.loads());
        assertEquals(1, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void CHM_01_S5_aRefusedLoadEndsInUnavailableWithoutInference(Operation operation) {
        FakeEngine.set("load.status", "500");
        operation.send().statusCode(503).contentType("application/json").body("code", equalTo("UNAVAILABLE"));
        assertEquals(1, operation.loads());
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    @Test
    void CHM_01_S4_loadsNoModelTheEngineHasInMemory() {
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"approved-embed:latest\"},{\"name\":\"modele-analyse:latest\"}]}");
        Operation.VECTORS.send().statusCode(200);
        Operation.GENERATION.send().statusCode(200);
        assertEquals(0, Operation.VECTORS.loads() + Operation.GENERATION.loads());
    }

    /** The engine would load the model again during the inference, within the time of the request. */
    @Test
    void CHM_01_S6_loadsAModelInMemoryWithAnotherContext() {
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"modele-analyse:latest\",\"context_length\":8192}]}");
        Operation.GENERATION.send().statusCode(200);
        assertEquals(1, Operation.GENERATION.loads());
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"modele-analyse:latest\",\"context_length\":4096}]}");
        Operation.GENERATION.send().statusCode(200);
        assertEquals(1, Operation.GENERATION.loads());
    }

    private void awaitIdleUnchecked() {
        try {
            awaitIdle();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void awaitIdle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
    }
}
