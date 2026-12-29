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

/** A delay without effect stops the start of the application, which writes its key and its value (CFG-01). */
@QuarkusMainTest
@TestProfile(ZeroDelayStartupTest.ZeroRefreshPeriod.class)
@Timeout(60)
class ZeroDelayStartupTest {

    private static final String KEY = "heimdall.engine.refresh-period";

    /** An application that starts anyway exits with 0. */
    public static class ZeroRefreshPeriod implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", KEY, "0S");
        }
    }

    @Test
    void CFG_01_S1_stopsTheStartOfAnApplicationWhoseDelayIsZero(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        String output = result.getOutput() + result.getErrorOutput();
        assertTrue(output.contains(KEY + " (PT0S) must be above zero"), output);
    }
}
