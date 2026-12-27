package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.domain.VectorProfile;
import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Vector policy read from the settings of the operator: a model or an embedding manifest, never both (VEC-11, VEC-12). */
class VectorSettingsTest {

    private static final String MODEL = "heimdall.vectors.model";
    private static final String MANIFEST_KEY = "heimdall.vectors.profile-manifest";
    private static final String STATUSES = "heimdall.profiles.admitted-statuses";
    private static final Path MANIFEST = Path.of("src/test/resources/profiles/embedding.yaml");

    @TempDir
    Path folder;

    @Test
    void VEC_11_readsAModelAManifestOrNoPolicy() throws IOException {
        assertEquals(Optional.empty(), policy(Map.of(MODEL, "embed:latest"), Map.of()).profile());
        VectorProfile profile = policy(Map.of(MANIFEST_KEY, MANIFEST.toString(), STATUSES, "experimental"), Map.of()).profile().orElseThrow();
        assertEquals("essai-vecteurs 3", profile.id() + " " + profile.dimension());
        assertEquals(profile, policy(Map.of(), Map.of("HEIMDALL_VECTORS_PROFILE_MANIFEST", MANIFEST.toString(),
                "HEIMDALL_PROFILES_ADMITTED_STATUSES", "experimental")).profile().orElseThrow());
    }

    @Test
    void VEC_11_S3_stopsTheStartOnBothKeysOrNeitherAndNamesThem() throws IOException {
        for (Map<String, String> settings : List.of(Map.of(MODEL, "embed:latest", MANIFEST_KEY, MANIFEST.toString(), STATUSES, "experimental"),
                Map.<String, String>of())) {
            String message = refusal(settings);
            assertTrue(message.contains(MODEL) && message.contains(MANIFEST_KEY), message);
        }
    }

    @Test
    void VEC_11_S2_S4_stopsTheStartOnAnotherTypeAndOnAMissingDimension() throws IOException {
        assertEquals(MANIFEST_KEY + ": MANIFEST_INVALID: type, embedding expected", refusal(changed("type: embedding", "type: generation")));
        assertEquals(MANIFEST_KEY + ": MANIFEST_INVALID: vector_dimension", refusal(changed("vector_dimension: 3", "")));
        assertEquals(MANIFEST_KEY + ": MANIFEST_INVALID: file", refusal(Map.of(MANIFEST_KEY, "absent.yaml", STATUSES, "experimental")));
    }

    @Test
    void VEC_12_S1_stopsTheStartOnAStatusThatIsNotAdmittedAndNamesIt() throws IOException {
        assertEquals(MANIFEST_KEY + ": The status design of the profile essai-vecteurs 0.1.0 is not admitted by " + STATUSES,
                refusal(changed("status: experimental", "status: design")));
        String message = refusal(Map.of(MANIFEST_KEY, MANIFEST.toString()));
        assertTrue(message.startsWith(MANIFEST_KEY + ": ") && message.contains(STATUSES), message);
    }

    @Test
    void VEC_12_S2_stopsTheStartOnAManifestWithoutADigest() throws IOException {
        assertEquals(MANIFEST_KEY + ": MANIFEST_INVALID: runtime.digest_prefix", refusal(changed("  full_digest: ", "  note: ")));
    }

    /** Settings that name a copy of the manifest with one change. */
    private Map<String, String> changed(String original, String replacement) throws IOException {
        Path copy = Files.writeString(folder.resolve("manifest.yaml"), Files.readString(MANIFEST).replace(original, replacement));
        return Map.of(MANIFEST_KEY, copy.toString(), STATUSES, "experimental");
    }

    private static String refusal(Map<String, String> settings) {
        return assertThrows(IllegalStateException.class, () -> policy(settings, Map.of())).getMessage();
    }

    /** Vector use case of the settings: no test of this class calls its engine. */
    private static EmbedUseCase policy(Map<String, String> settings, Map<String, String> variables) throws IOException {
        Map<String, String> operator = new HashMap<>(Map.of("heimdall.vectors.reference-version", "0.32.0"));
        operator.putAll(settings);
        GatewayConfig config = new SmallRyeConfigBuilder().addDefaultInterceptors().addDiscoveredConverters().withMapping(GatewayConfig.class)
                .withSources(new PropertiesConfigSource(Path.of("src/main/resources/application.properties").toUri().toURL(), 100),
                        new PropertiesConfigSource(operator, "operator", 200), new EnvConfigSource(variables, 300))
                .build().getConfigMapping(GatewayConfig.class);
        return new GatewayFactory().embed(config, null, null, new ObjectMapper());
    }
}
