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

/** A generation usage that names both a model and a manifest stops the start of the application (GNR-03). */
@QuarkusMainTest
@TestProfile(GenerationStartupTest.ContradictoryRoute.class)
@Timeout(60)
class GenerationStartupTest {

    private static final String USAGE = "heimdall.clients.atlas.generation.contradictoire";

    /** Adds to a known client a usage that no route can be built from; an application that starts anyway exits with 0. */
    public static class ContradictoryRoute implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", USAGE + ".model", "local:7b",
                    USAGE + ".profile-manifest", "src/test/resources/profiles/embedded-generation.yaml");
        }
    }

    @Test
    void GNR_03_stopsTheStartOfAnApplicationWithAnInvalidRoute(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        assertTrue(result.getErrorOutput().contains(USAGE) || result.getOutput().contains(USAGE),
                () -> "the refusal names the usage, exit " + result.exitCode() + ": " + result.getOutput() + result.getErrorOutput());
    }
}
