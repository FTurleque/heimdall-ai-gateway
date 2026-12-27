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

/** A vector policy that names both a model and a valid embedding manifest stops the start of the application (VEC-11). */
@QuarkusMainTest
@TestProfile(VectorProfileStartupTest.ModelAndManifest.class)
@Timeout(60)
class VectorProfileStartupTest {

    private static final String MODEL = "heimdall.vectors.model";
    private static final String MANIFEST = "heimdall.vectors.profile-manifest";

    /** Declares both keys. An application that starts anyway exits with 0. */
    public static class ModelAndManifest implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(StartedApplicationExit.PROPERTY, "true", MODEL, "approved-embed:latest",
                    MANIFEST, "src/test/resources/profiles/embedding.yaml");
        }
    }

    @Test
    void VEC_11_S3_stopsOnAModelNextToTheManifestAndNamesBothKeys(QuarkusMainLauncher launcher) {
        LaunchResult result = launcher.launch();
        assertNotEquals(0, result.exitCode());
        String output = result.getOutput() + result.getErrorOutput();
        assertTrue(output.contains(MODEL) && output.contains(MANIFEST), output);
    }
}
