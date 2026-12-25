package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.junit.main.LaunchResult;
import io.quarkus.test.junit.main.QuarkusMainLauncher;
import io.quarkus.test.junit.main.QuarkusMainTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** A ceiling the server would cut before its end stops the start of the application (BRN-03). */
@QuarkusMainTest
@TestProfile(CeilingStartupTest.AtTheIdleDelay.class)
@Timeout(60)
class CeilingStartupTest {

    private static final String CEILING = "heimdall.generation.max-total-ceiling";
    private static final String IDLE = "quarkus.http.idle-timeout";

    /** Sets the ceiling to the delay after which the server closes a silent connection. An application that starts anyway exits with 0. */
    public static class AtTheIdleDelay implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", CEILING, "60S", IDLE, "60S");
        }
    }

    @Test
    void BRN_03_stopsTheStartOfAnApplicationWhoseCeilingReachesTheIdleDelay(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        String output = result.getOutput() + result.getErrorOutput();
        for (String key : new String[] {CEILING, IDLE}) {
            assertTrue(output.contains(key), () -> "the refusal names " + key + ", exit " + result.exitCode() + ": " + output);
        }
    }
}
