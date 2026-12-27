package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Model of the summaries between two requests, on the simulated engine (CHM-03). */
@QuarkusTest
@TestProfile(KeeperContractTest.ShortPeriod.class)
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class KeeperContractTest {

    /** Period short enough for several extensions during a test. */
    public static class ShortPeriod implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.engine.refresh-period", "50ms");
        }
    }

    @BeforeEach
    void warm() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.reset();
    }

    @Test
    void CHM_03_S2_extendsTheModelWithoutWaitingForARequest() throws InterruptedException {
        while (FakeEngine.loads() < 2) {
            Thread.sleep(10);
        }
        String load = FakeEngine.get("load");
        assertTrue(load.contains("approved-model") && load.contains("\"num_ctx\":8192") && load.contains("\"keep_alive\":300"), load);
        assertEquals(0, FakeEngine.calls());
    }

    /** Extending it would load it again: the engine changes the context by a new load. */
    @Test
    void CHM_03_S1_leavesTheModelThatServesAnotherContext() throws InterruptedException {
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"approved-model:latest\",\"context_length\":4096}]}");
        Thread.sleep(200);
        int loads = FakeEngine.loads();
        Thread.sleep(500);
        assertEquals(loads, FakeEngine.loads());
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"approved-model:latest\",\"context_length\":8192}]}");
        while (FakeEngine.loads() == loads) {
            Thread.sleep(10);
        }
        assertEquals(0, FakeEngine.calls());
    }
}
