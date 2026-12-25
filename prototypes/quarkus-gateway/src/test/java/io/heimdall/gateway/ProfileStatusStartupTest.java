package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** The application starts with an admitted status, and with the same routes stops on another list (PID-01). */
@QuarkusMainTest
@TestProfile(ProfileStatusStartupTest.TwoManifests.class)
@Timeout(120)
class ProfileStatusStartupTest {

    private static final String STATUSES = "heimdall.profiles.admitted-statuses";

    /** A profile for the summary and one for a usage; an application that starts exits with 0. */
    public static class TwoManifests implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", "heimdall.engine.instruction", "",
                    "heimdall.engine.profile-manifest", "src/test/resources/profiles/embedded.yaml");
        }
    }

    @Test
    void PID_01_S1_startsWithAnAdmittedStatus(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertEquals(0, result.exitCode(), () -> result.getOutput() + result.getErrorOutput());
    }

    @Test
    void PID_01_S2_S3_stopsOnAStatusOutsideTheListAndOnAListThatAdmitsDesign(QuarkusMainLauncher launcher) {
        for (String statuses : new String[] {"stable", "experimental,design"}) {
            System.setProperty(STATUSES, statuses);
            try {
                LaunchResult result = launcher.launch();
                assertNotEquals(0, result.exitCode(), statuses);
                String output = result.getOutput() + result.getErrorOutput();
                assertTrue(output.contains(STATUSES), () -> "the refusal names " + STATUSES + ": " + output);
            } finally {
                System.clearProperty(STATUSES);
            }
        }
    }
}
