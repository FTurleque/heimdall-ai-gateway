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

/** A next token taken from a variable that does not exist stops the start of the application (JET-03). */
@QuarkusMainTest
@TestProfile(NextTokenStartupTest.UnresolvedNextToken.class)
@Timeout(60)
class NextTokenStartupTest {

    private static final String KEY = "heimdall.clients.argos.next-token";

    /** Adds the unresolved token to a known client; an application that starts anyway exits with 0. */
    public static class UnresolvedNextToken implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", KEY, "${VARIABLE_ABSENTE}");
        }
    }

    @Test
    void JET_03_S4_stopsTheStartOfAnApplicationWhoseNextTokenDoesNotResolve(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        assertTrue(result.getErrorOutput().contains(KEY) || result.getOutput().contains(KEY),
                () -> "the refusal names the key, exit " + result.exitCode() + ": " + result.getOutput() + result.getErrorOutput());
    }
}
