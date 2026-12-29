package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.VectorSignature;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** {@code POST /v1/vectors} with a policy that names a synthetic embedding manifest (VEC-10 to VEC-12). */
@QuarkusTest
@TestProfile(VectorProfileContractTest.EmbeddingManifest.class)
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class VectorProfileContractTest {

    /** Replaces the model of the common test configuration with the manifest, which declares three dimensions. */
    public static class EmbeddingManifest implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.vectors.model", "", "heimdall.vectors.profile-manifest", "src/test/resources/profiles/embedding.yaml");
        }
    }

    private static final String USE_CASE = "io.heimdall.gateway.application.EmbedUseCase";

    @Inject
    AdmissionGate gate;

    @BeforeEach
    void idle() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
        FakeEngine.reset();
        FakeEngine.set("embed.dimension", "3");
    }

    private static ValidatableResponse vectors() {
        return given().auth().oauth2("test-token-minos-test-token-minos").contentType("application/json").body("{\"texts\":[\"a\",\"b\"]}")
                .post("/v1/vectors").then().header("Heimdall-Profile", nullValue());
    }

    private void refused(int status, String code) {
        vectors().statusCode(status).body("code", equalTo(code)).body("$", not(hasKey("vectors"))).body("$", not(hasKey("signature")));
        assertEquals(0, gate.active() + gate.queued());
    }

    private static void vectorsAre(String state) {
        given().get("/health/ready").then().body("vectors", equalTo(state));
    }

    @Test
    void VEC_10_S1_VEC_11_S1_servesTheModelOfTheManifestWithTheUsualSignature() {
        vectors().statusCode(200).body("signature.dimension", equalTo(3))
                .body("signature.id", equalTo(VectorSignature.of("sha256:" + FakeEngine.DIGEST, 3, "ollama/0.32.0").id()));
        assertTrue(FakeEngine.get("embed.body").contains("\"model\":\"approved-embed:latest\""), FakeEngine.get("embed.body"));
        vectorsAre("ready");
    }

    @Test
    void VEC_10_S2_refusesAnotherDimensionAndGivesTheSlotBack() {
        FakeEngine.set("embed.dimension", "4");
        refused(502, "BAD_RESPONSE");
        assertEquals(1, FakeEngine.embedCalls());
        FakeEngine.set("embed.dimension", "3");
        vectors().statusCode(200);
    }

    @Test
    void VEC_12_S3_refusesAReplacedModelWithoutInferenceAndLogsTheCauseOnce() {
        try (LogCapture log = new LogCapture(USE_CASE)) {
            FakeEngine.set("tags.digest", FakeEngine.OTHER_DIGEST);
            refused(503, "UNAVAILABLE");
            refused(503, "UNAVAILABLE");
            vectorsAre("unavailable");
            assertEquals(0, FakeEngine.embedCalls());
            FakeEngine.set("tags.digest", FakeEngine.DIGEST);
            vectors().statusCode(200);
            assertEquals(List.of("profile runtime refused: profile=essai-vecteurs version=0.1.0 cause=ANOTHER_DIGEST",
                    "profile runtime accepted again: profile=essai-vecteurs version=0.1.0"), log.lines());
        }
    }

    @Test
    void VEC_12_S4_refusesAnOlderEngineWithoutInference() {
        FakeEngine.set("version", "0.31.1");
        refused(503, "UNAVAILABLE");
        vectorsAre("unavailable");
        assertEquals(0, FakeEngine.embedCalls());
        FakeEngine.set("version", "0.31.2");
        vectors().statusCode(200);
        vectorsAre("ready");
    }

    @Test
    void VEC_12_keepsRefusingAModelReplacedDuringTheBatch() {
        FakeEngine.set("next.digest", FakeEngine.OTHER_DIGEST);
        refused(503, "UNAVAILABLE");
        assertEquals(1, FakeEngine.embedCalls());
    }

    @Test
    void namesTheProfileInTheLogLineOfABatchWithoutItsRuntimeNorItsDigest() {
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest.VectorResource")) {
            vectors().statusCode(200);
            String lines = String.join("\n", log.lines());
            assertTrue(lines.contains(" profile=essai-vecteurs version=0.1.0"), lines);
            assertFalse(lines.contains("approved-embed") || lines.contains(FakeEngine.DIGEST.substring(0, 12)), lines);
        }
    }
}
