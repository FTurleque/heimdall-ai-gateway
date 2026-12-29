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

/** A template that puts the text between other tags stops the start of the application (INJ-05). */
@QuarkusMainTest
@TestProfile(SummaryTemplateStartupTest.OtherTags.class)
@Timeout(60)
class SummaryTemplateStartupTest {

    private static final String KEY = "heimdall.engine.message-template";

    /** An application that starts anyway exits with 0. */
    public static class OtherTags implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", KEY, "<texte>{text}</texte>");
        }
    }

    @Test
    void INJ_05_stopsTheStartOfAnApplicationWhoseTemplateHasOtherTags(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        String output = result.getOutput() + result.getErrorOutput();
        assertTrue(output.contains(KEY + ": "), output);
        assertTrue(output.contains("<article>"), output);
    }
}
