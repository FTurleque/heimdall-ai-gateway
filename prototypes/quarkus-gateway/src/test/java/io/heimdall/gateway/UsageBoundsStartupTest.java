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

/** A usage one second above the ceiling of the server stops the start of the application (BRN-03). */
@QuarkusMainTest
@TestProfile(UsageBoundsStartupTest.AboveTheCeiling.class)
@Timeout(60)
class UsageBoundsStartupTest {

    private static final String USAGE = "heimdall.clients.atlas.generation.longue";
    private static final String CEILING = "heimdall.generation.max-total-ceiling";

    /** Declares the usage and the ceiling. An application that starts anyway exits with 0. */
    public static class AboveTheCeiling implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", CEILING, "20S", USAGE + ".model", "local:7b",
                    USAGE + ".max-total", "21S");
        }
    }

    @Test
    void BRN_03_S2_stopsTheStartOfAnApplicationWhoseUsageExceedsTheCeiling(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        String output = result.getOutput() + result.getErrorOutput();
        for (String key : new String[] {USAGE + ".max-total", CEILING}) {
            assertTrue(output.contains(key), () -> "the refusal names " + key + ", exit " + result.exitCode() + ": " + output);
        }
    }
}
