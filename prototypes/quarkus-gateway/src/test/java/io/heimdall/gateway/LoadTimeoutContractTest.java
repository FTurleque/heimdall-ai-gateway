package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Load that the simulated engine never ends (CHM-02). */
@QuarkusTest
@TestProfile(LoadTimeoutContractTest.ShortLoad.class)
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class LoadTimeoutContractTest {

    /** Longest load, above the time of a request so that the request ends first. */
    public static class ShortLoad implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.engine.load-timeout", "2500ms");
        }
    }

    @Inject
    AdmissionGate gate;

    @BeforeEach
    void coldEngine() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
        awaitFreeSlot();
        FakeEngine.reset();
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"other\"}]}");
    }

    @AfterEach
    void release() {
        FakeEngine.set("load.hold", "0");
    }

    @Test
    void CHM_02_S3_anEndlessLoadIsInterruptedAndFreesTheSlot() {
        FakeEngine.set("load.hold", "1");
        List<String> lines = PromptStrategyContractTest.capture(() -> {
            generate().statusCode(504).body("code", equalTo("TIMEOUT"));
            assertEquals(1, gate.active(), "the load keeps the slot after the answer");
            awaitFreeSlotUnchecked();
        });
        String logged = "model load operation=generation outcome=TIMEOUT durationMs=";
        assertEquals(1, lines.stream().filter(line -> line.startsWith(logged)).count(), lines.toString());
        assertEquals(0, FakeEngine.calls());
        FakeEngine.set("load.hold", "0");
        generate().statusCode(200);
    }

    private static ValidatableResponse generate() {
        return given().auth().oauth2("test-token-atlas-test-token-atlas").contentType("application/json")
                .body("{\"usage\":\"analyse\",\"instruction\":\"Consigne.\",\"text\":\"Un texte.\"}").post("/v1/generations").then();
    }

    private void awaitFreeSlotUnchecked() {
        try {
            awaitFreeSlot();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void awaitFreeSlot() throws InterruptedException {
        while (gate.active() + gate.queued() > 0) {
            Thread.sleep(5);
        }
    }
}
