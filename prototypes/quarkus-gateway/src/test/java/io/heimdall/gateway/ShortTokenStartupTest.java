package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

/** A next token one character short stops the start of the application, which writes its key and never its value (JET-05). */
@QuarkusMainTest
@TestProfile(ShortTokenStartupTest.ShortNextToken.class)
@Timeout(60)
class ShortTokenStartupTest {

    private static final String KEY = "heimdall.clients.argos.next-token";
    private static final String TOO_SHORT = "SENTINELLE-SENTINELLE-SENTINELL";

    /** Shortens the next token of a known client; an application that starts anyway exits with 0. */
    public static class ShortNextToken implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", KEY, TOO_SHORT);
        }
    }

    @Test
    void JET_05_S3_stopsTheStartOfAnApplicationWhoseNextTokenIsTooShort(QuarkusMainLauncher launcher) {
        assertEquals(31, TOO_SHORT.length());
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        String output = result.getOutput() + result.getErrorOutput();
        assertTrue(output.contains(KEY + " holds less than 32 characters"), output);
        assertFalse(output.contains("SENTINELLE"), "the token is in the output");
    }
}
