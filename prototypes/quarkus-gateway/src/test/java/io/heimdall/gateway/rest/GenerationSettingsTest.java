package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Usages of each application, read from the settings of the operator: one route per usage (GNR-03, GNR-04). */
class GenerationSettingsTest {

    private static final String ARGOS = "heimdall.clients.argos.generation.";
    private static final Duration COMMON_TOTAL = Duration.ofSeconds(30);
    private static final String TOTAL_CEILING = "heimdall.generation.max-total-ceiling";
    private static final String LENGTH_CEILING = "heimdall.generation.max-output-length-ceiling";
    private static final String MANIFEST = "src/test/resources/profiles/embedded-generation.yaml";
    private static final String STATUSES = "heimdall.profiles.admitted-statuses";
    private static final Optional<ModelProfile> PROFILE = Optional.of(
            TestProfiles.published("essai-generation", "modele-integre", PromptStrategy.EMBEDDED, 4_096, 256, "0.31.2"));
    private static final Map<String, String> CLIENTS = Map.of("heimdall.clients.argos.token", "fictif-argos-fictif-argos-fictif-argos",
            "heimdall.clients.argos.operations", "summary,generation", "heimdall.clients.jarvis.token", "fictif-jarvis-fictif-jarvis-fictif-jarvis",
            "heimdall.clients.jarvis.operations", "generation", "heimdall.clients.minos.token", "fictif-minos-fictif-minos-fictif-minos",
            "heimdall.clients.minos.operations", "vectors");

    @TempDir
    Path folder;

    @Test
    void GNR_03_S3_readsTwoUsagesOfOneApplicationAsTwoModelsAndTwoBounds() throws IOException {
        GenerationRoutes routes = routes(Map.of(ARGOS + "fiche-reglementaire.model", "local:7b",
                ARGOS + "fiche-reglementaire.output-tokens", "300", ARGOS + "analyse.model", "autre:1b",
                ARGOS + "analyse.context-tokens", "4096", ARGOS + "analyse.output-tokens", "128"), Map.of());
        // The bounds a usage leaves out are those of the engine in the shipped configuration.
        assertEquals(new GenerationRoute("local:7b", new RuntimeRule(PromptStrategy.INJECTED, 16_384, 300), COMMON_TOTAL, 4_000, Optional.empty()), routes.route(client("argos"), "fiche-reglementaire"));
        assertEquals(new GenerationRoute("autre:1b", new RuntimeRule(PromptStrategy.INJECTED, 4_096, 128), COMMON_TOTAL, 4_000, Optional.empty()), routes.route(client("argos"), "analyse"));
    }

    @Test
    void GNR_03_S2_readsAUsageOfTheSameNameForTwoApplications() throws IOException {
        GenerationRoutes routes = routes(Map.of(ARGOS + "fiche.model", "local:7b", "heimdall.clients.jarvis.generation.fiche.model", "autre:1b"),
                Map.of());
        assertEquals("local:7b", routes.route(client("argos"), "fiche").model());
        assertEquals("autre:1b", routes.route(client("jarvis"), "fiche").model());
        assertEquals(400, routes.route(client("jarvis"), "fiche").runtime().outputTokens());
    }

    @Test
    void takesTheModelTheStrategyAndTheBoundsOfAManifest() throws IOException {
        GenerationRoutes routes = routes(Map.of("heimdall.clients.jarvis.generation.approfondir.profile-manifest", MANIFEST, STATUSES, "experimental"),
                Map.of());
        assertEquals(new GenerationRoute("modele-integre", new RuntimeRule(PromptStrategy.EMBEDDED, 4_096, 256), COMMON_TOTAL, 4_000, PROFILE), routes.route(client("jarvis"), "approfondir"));
    }

    @Test
    void GNR_04_S2_declaresNoUsageForAnApplicationWithoutSettings() throws IOException {
        GenerationRoutes routes = routes(Map.of("heimdall.clients.jarvis.generation.approfondir.model", "local:7b"), Map.of());
        assertTrue(routes.declares(client("jarvis"), "approfondir"));
        for (String alias : new String[] {"argos", "minos"}) {
            assertFalse(routes.declares(client(alias), "approfondir"));
            assertEquals(Code.FORBIDDEN, assertThrows(GatewayFailure.class, () -> routes.route(client(alias), "approfondir")).code());
        }
    }

    @Test
    void readsARouteFromVariables() throws IOException {
        GenerationRoutes routes = routes(Map.of(), Map.of("HEIMDALL_CLIENTS_ARGOS_GENERATION_FICHE_MODEL", "local:7b",
                "HEIMDALL_CLIENTS_ARGOS_GENERATION_FICHE_OUTPUT_TOKENS", "200"));
        assertEquals(new GenerationRoute("local:7b", new RuntimeRule(PromptStrategy.INJECTED, 16_384, 200), COMMON_TOTAL, 4_000, Optional.empty()), routes.route(client("argos"), "fiche"));
    }

    @ParameterizedTest
    @CsvSource({"output-tokens,300,,", "context-tokens,4096,,", "model,local:7b,profile-manifest," + MANIFEST,
            "profile-manifest," + MANIFEST + ",context-tokens,4096", "profile-manifest," + MANIFEST + ",output-tokens,128",
            "profile-manifest,src/test/resources/profiles/absent.yaml,,", "model,local:7b,output-tokens,0",
            "model,local:7b,output-tokens,16384", "model,local:7b,context-tokens,400", "model,distant:cloud,,"})
    void stopsTheStartOnAnIncompleteRouteAndNamesIt(String first, String firstValue, String second, String secondValue) throws IOException {
        Map<String, String> settings = new HashMap<>(Map.of(ARGOS + "fiche." + first, firstValue, STATUSES, "experimental"));
        if (second != null) {
            settings.put(ARGOS + "fiche." + second, secondValue);
        }
        GatewayConfig config = config(settings, Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter()));
        assertTrue(refusal.getMessage().startsWith(ARGOS + "fiche: "), refusal.getMessage());
    }

    @Test
    void PID_01_S2_stopsTheStartOnAStatusOutsideTheListAndNamesTheRouteTheProfileAndTheStatus() throws IOException {
        GatewayConfig config = config(Map.of(ARGOS + "fiche.profile-manifest", MANIFEST, STATUSES, "stable,candidate"), Map.of());
        String message = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter())).getMessage();
        assertEquals(ARGOS + "fiche: The status experimental of the profile essai-generation 0.1.0 is not admitted by " + STATUSES, message);
    }

    @Test
    void PID_01_stopsTheStartOnAManifestWithoutTheKeyAndNamesIt() throws IOException {
        for (Map<String, String> settings : List.of(Map.of(ARGOS + "fiche.profile-manifest", MANIFEST),
                Map.of(ARGOS + "fiche.profile-manifest", MANIFEST, STATUSES, ""))) {
            GatewayConfig config = config(settings, Map.of());
            String message = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter())).getMessage();
            assertTrue(message.startsWith(ARGOS + "fiche: ") && message.contains(STATUSES), message);
        }
    }

    /** Refused even when no route names a manifest: the list would be wrong the day one does. */
    @ParameterizedTest
    @ValueSource(strings = {"design", "retired", "experimental,design", "stable,retired", "inconnu"})
    void PID_01_S3_stopsTheStartOnAListThatAdmitsAStatusNeverServed(String statuses) throws IOException {
        GatewayConfig config = config(Map.of(STATUSES, statuses), Map.of());
        String message = assertThrows(IllegalStateException.class, () -> new GatewayFactory().modelProfile(config)).getMessage();
        assertTrue(message.startsWith(STATUSES + ": "), message);
    }

    @Test
    void PID_01_S4_appliesTheSameRulesToTheManifestOfTheSummary() throws IOException {
        String key = "heimdall.engine.profile-manifest";
        Map<String, String> summary = Map.of(key, "src/test/resources/profiles/embedded.yaml", "heimdall.engine.instruction", "");
        Map<String, String> admitted = new HashMap<>(summary);
        admitted.put(STATUSES, " experimental , stable ");
        assertEquals(Optional.of("essai-embedded@0.1.0"), new GatewayFactory().modelProfile(config(admitted, Map.of())).label());
        Path design = Files.writeString(folder.resolve("design.yaml"), Files.readString(Path.of("src/test/resources/profiles/embedded.yaml"))
                .replace("status: experimental", "status: design"));
        Map<String, String> refused = new HashMap<>(admitted);
        refused.put(key, design.toString());
        GatewayConfig config = config(refused, Map.of());
        String message = assertThrows(IllegalStateException.class, () -> new GatewayFactory().modelProfile(config)).getMessage();
        assertEquals(key + ": The status design of the profile essai-embedded 0.1.0 is not admitted by " + STATUSES, message);
        GatewayConfig without = config(summary, Map.of());
        String missing = assertThrows(IllegalStateException.class, () -> new GatewayFactory().modelProfile(without)).getMessage();
        assertTrue(missing.startsWith(key + ": ") && missing.contains(STATUSES), missing);
    }

    @Test
    void PID_02_S3_stopsTheStartOnAManifestWithoutADigestAndNamesTheField() throws IOException {
        Path manifest = Files.writeString(folder.resolve("sans-condense.yaml"), Files.readString(Path.of(MANIFEST))
                .replaceAll("(?m)^  full_digest:.*\\R", ""));
        GatewayConfig config = config(Map.of(ARGOS + "fiche.profile-manifest", manifest.toString(), STATUSES, "experimental"), Map.of());
        assertEquals(ARGOS + "fiche: MANIFEST_INVALID: runtime.digest_prefix",
                assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter())).getMessage());
    }

    @Test
    void BRN_03_S1_readsTheBoundsOfAUsageUpToTheCeilings() throws IOException {
        GenerationRoutes routes = routes(Map.of(TOTAL_CEILING, "90S", LENGTH_CEILING, "12000", ARGOS + "fiche.model", "local:7b",
                ARGOS + "fiche.max-total", "90S", ARGOS + "fiche.max-output-length", "12000", ARGOS + "breve.model", "local:7b",
                ARGOS + "breve.max-total", "5S", ARGOS + "commune.model", "local:7b"), Map.of());
        assertBounds(Duration.ofSeconds(90), 12_000, routes.route(client("argos"), "fiche"));
        assertBounds(Duration.ofSeconds(5), 4_000, routes.route(client("argos"), "breve"));
        assertBounds(COMMON_TOTAL, 4_000, routes.route(client("argos"), "commune"));
    }

    @Test
    void BRN_03_setsTheBoundsOfAProfileFromVariables() throws IOException {
        String usage = "HEIMDALL_CLIENTS_ARGOS_GENERATION_FICHE_";
        GenerationRoutes routes = routes(Map.of(), Map.of("HEIMDALL_GENERATION_MAX_TOTAL_CEILING", "120S",
                "HEIMDALL_GENERATION_MAX_OUTPUT_LENGTH_CEILING", "8000", usage + "PROFILE_MANIFEST", MANIFEST, usage + "MAX_TOTAL", "60S",
                "HEIMDALL_PROFILES_ADMITTED_STATUSES", "experimental", usage + "MAX_OUTPUT_LENGTH", "6000"));
        assertEquals(new GenerationRoute("modele-integre", new RuntimeRule(PromptStrategy.EMBEDDED, 4_096, 256), Duration.ofSeconds(60), 6_000, PROFILE),
                routes.route(client("argos"), "fiche"));
    }

    @Test
    void BRN_03_takesTheCommonTotalTimeAsItsShippedCeiling() throws IOException {
        GenerationRoutes routes = routes(Map.of("heimdall.admission.max-total", "45S", ARGOS + "fiche.model", "local:7b", ARGOS + "fiche.max-total",
                "45S", ARGOS + "commune.model", "local:7b"), Map.of());
        assertBounds(Duration.ofSeconds(45), 4_000, routes.route(client("argos"), "fiche"));
        assertBounds(Duration.ofSeconds(45), 4_000, routes.route(client("argos"), "commune"));
    }

    @ParameterizedTest
    @CsvSource({"max-total,31S,PT31S," + TOTAL_CEILING, "max-total,0S,PT0S," + TOTAL_CEILING, "max-total,PT-1S,PT-1S," + TOTAL_CEILING,
            "max-output-length,4001,4001," + LENGTH_CEILING, "max-output-length,0,0," + LENGTH_CEILING, "max-output-length,-1,-1," + LENGTH_CEILING})
    void BRN_03_S2_S3_CFG_01_S1_S2_stopsTheStartOnABoundOutsideItsCeilingAndNamesBothKeysAndTheValue(String key, String value, String shown, String ceiling) throws IOException {
        GatewayConfig config = config(Map.of(ARGOS + "fiche.model", "local:7b", ARGOS + "fiche." + key, value), Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter()));
        assertTrue(refusal.getMessage().startsWith(ARGOS + "fiche." + key + ": " + shown + " is not above zero"), refusal.getMessage());
        assertTrue(refusal.getMessage().contains(ceiling), refusal.getMessage());
    }

    @ParameterizedTest
    @CsvSource({TOTAL_CEILING + ",29S", LENGTH_CEILING + ",3999"})
    void BRN_03_stopsTheStartOnACeilingBelowTheCommonBound(String key, String value) throws IOException {
        GatewayConfig config = config(Map.of(key, value), Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter()));
        assertTrue(refusal.getMessage().startsWith(key), refusal.getMessage());
    }

    /** A usage without its own time keeps the common one: the refusal names the key of the operator, not the usage. */
    @ParameterizedTest
    @CsvSource({"0S,PT0S", "PT-1S,PT-1S"})
    void CFG_01_S1_S2_stopsTheStartOnACommonTotalTimeThatIsNotAboveZeroAndNamesIt(String value, String shown) throws IOException {
        for (Map<String, String> usages : List.of(Map.<String, String>of(), Map.of(ARGOS + "fiche.model", "local:7b"))) {
            Map<String, String> settings = new HashMap<>(usages);
            settings.put("heimdall.admission.max-total", value);
            GatewayConfig config = config(settings, Map.of());
            String message = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter())).getMessage();
            assertEquals("heimdall.admission.max-total (" + shown + ") must be above zero", message);
        }
    }

    @Test
    void CFG_01_S3_acceptsATotalTimeOfOneMillisecond() throws IOException {
        GenerationRoutes routes = routes(Map.of("heimdall.admission.max-total", "PT0.001S", ARGOS + "fiche.model", "local:7b", ARGOS + "breve.model", "local:7b",
                ARGOS + "breve.max-total", "PT0.001S"), Map.of());
        assertBounds(Duration.ofMillis(1), 4_000, routes.route(client("argos"), "fiche"));
        assertBounds(Duration.ofMillis(1), 4_000, routes.route(client("argos"), "breve"));
    }

    @Test
    void stopsTheStartOnAUsageOutsideTheFormOfTheContract() throws IOException {
        GatewayConfig config = config(Map.of(ARGOS + "Fiche.model", "local:7b"), Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter()));
        assertTrue(refusal.getMessage().contains("argos"), refusal.getMessage());
    }

    private static void assertBounds(Duration maxTotal, int maxOutputLength, GenerationRoute route) {
        assertEquals(maxTotal, route.maxTotal());
        assertEquals(maxOutputLength, route.maxOutputLength());
    }

    private static Client client(String alias) {
        return new Client(alias, Set.of("generation"), new ClientLimits(4, 600));
    }

    private static GenerationRoutes routes(Map<String, String> settings, Map<String, String> variables) throws IOException {
        return new GatewayFactory().generationRoutes(config(settings, variables), adapter());
    }

    /** Adapter of the shipped configuration: no test of this class calls its engine. */
    private static OllamaAdapter adapter() throws IOException {
        GatewayFactory factory = new GatewayFactory();
        GatewayConfig config = config(Map.of(), Map.of());
        ObjectMapper json = new ObjectMapper();
        return factory.ollama(config, factory.modelProfile(config), json, factory.instructionMeter(config, new AdmissionGate(1), json));
    }

    private static GatewayConfig config(Map<String, String> settings, Map<String, String> variables) throws IOException {
        Map<String, String> operator = new HashMap<>(CLIENTS);
        operator.putAll(settings);
        return new SmallRyeConfigBuilder().addDefaultInterceptors().addDiscoveredConverters().withMapping(GatewayConfig.class)
                .withSources(new PropertiesConfigSource(Path.of("src/main/resources/application.properties").toUri().toURL(), 100),
                        new PropertiesConfigSource(operator, "operator", 200), new EnvConfigSource(variables, 300))
                .build().getConfigMapping(GatewayConfig.class);
    }
}
