package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Service whose engine refuses the first load of the model of the summaries (Disponibilité). */
@QuarkusTest
@TestProfile(FirstLoadContractTest.RefusedLoad.class)
@Timeout(30)
class FirstLoadContractTest {

    /** The engine refuses the load from the start, and the keeper tries again soon. */
    public static class RefusedLoad implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.engine.refresh-period", "50ms");
        }

        @Override
        public List<TestResourceEntry> testResources() {
            return List.of(new TestResourceEntry(FakeEngine.class, Map.of("load.status", "500")));
        }

        @Override
        public boolean disableGlobalTestResources() {
            return true;
        }
    }

    @Test
    void RDY_01_isAliveButNotReadyUntilTheFirstLoadSucceeds() throws InterruptedException {
        while (FakeEngine.loads() < 2) {
            Thread.sleep(10);
        }
        given().get("/health/live").then().statusCode(200);
        given().get("/health/ready").then().statusCode(503);
        assertEquals(0, FakeEngine.calls());
        FakeEngine.set("load.status", "200");
        PromptStrategyContractTest.awaitReadiness(200);
    }
}
