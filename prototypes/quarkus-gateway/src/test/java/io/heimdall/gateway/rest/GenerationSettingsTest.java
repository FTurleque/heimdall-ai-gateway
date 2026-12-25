package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.ollama.OllamaAdapter;
import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Usages of each application, read from the settings of the operator: one route per usage (GNR-03, GNR-04). */
class GenerationSettingsTest {

    private static final String ARGOS = "heimdall.clients.argos.generation.";
    private static final String MANIFEST = "src/test/resources/profiles/embedded-generation.yaml";
    private static final Map<String, String> CLIENTS = Map.of("heimdall.clients.argos.token", "fictif-argos",
            "heimdall.clients.argos.operations", "summary,generation", "heimdall.clients.jarvis.token", "fictif-jarvis",
            "heimdall.clients.jarvis.operations", "generation", "heimdall.clients.minos.token", "fictif-minos",
            "heimdall.clients.minos.operations", "vectors");

    @Test
    void GNR_03_S3_readsTwoUsagesOfOneApplicationAsTwoModelsAndTwoBounds() throws IOException {
        GenerationRoutes routes = routes(Map.of(ARGOS + "fiche-reglementaire.model", "local:7b",
                ARGOS + "fiche-reglementaire.output-tokens", "300", ARGOS + "analyse.model", "autre:1b",
                ARGOS + "analyse.context-tokens", "4096", ARGOS + "analyse.output-tokens", "128"), Map.of());
        // The bounds a usage leaves out are those of the engine in the shipped configuration.
        assertEquals(new GenerationRoute("local:7b", PromptStrategy.INJECTED, 16_384, 300), routes.route(client("argos"), "fiche-reglementaire"));
        assertEquals(new GenerationRoute("autre:1b", PromptStrategy.INJECTED, 4_096, 128), routes.route(client("argos"), "analyse"));
    }

    @Test
    void GNR_03_S2_readsAUsageOfTheSameNameForTwoApplications() throws IOException {
        GenerationRoutes routes = routes(Map.of(ARGOS + "fiche.model", "local:7b", "heimdall.clients.jarvis.generation.fiche.model", "autre:1b"),
                Map.of());
        assertEquals("local:7b", routes.route(client("argos"), "fiche").model());
        assertEquals("autre:1b", routes.route(client("jarvis"), "fiche").model());
        assertEquals(400, routes.route(client("jarvis"), "fiche").outputTokens());
    }

    @Test
    void takesTheModelTheStrategyAndTheBoundsOfAManifest() throws IOException {
        GenerationRoutes routes = routes(Map.of("heimdall.clients.jarvis.generation.approfondir.profile-manifest", MANIFEST), Map.of());
        assertEquals(new GenerationRoute("modele-integre", PromptStrategy.EMBEDDED, 4_096, 256), routes.route(client("jarvis"), "approfondir"));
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
        assertEquals(new GenerationRoute("local:7b", PromptStrategy.INJECTED, 16_384, 200), routes.route(client("argos"), "fiche"));
    }

    @ParameterizedTest
    @CsvSource({"output-tokens,300,,", "context-tokens,4096,,", "model,local:7b,profile-manifest," + MANIFEST,
            "profile-manifest," + MANIFEST + ",context-tokens,4096", "profile-manifest," + MANIFEST + ",output-tokens,128",
            "profile-manifest,src/test/resources/profiles/absent.yaml,,", "model,local:7b,output-tokens,0",
            "model,local:7b,output-tokens,16384", "model,local:7b,context-tokens,400", "model,distant:cloud,,"})
    void stopsTheStartOnAnIncompleteRouteAndNamesIt(String first, String firstValue, String second, String secondValue) throws IOException {
        Map<String, String> settings = new HashMap<>(Map.of(ARGOS + "fiche." + first, firstValue));
        if (second != null) {
            settings.put(ARGOS + "fiche." + second, secondValue);
        }
        GatewayConfig config = config(settings, Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter()));
        assertTrue(refusal.getMessage().startsWith(ARGOS + "fiche: "), refusal.getMessage());
    }

    @Test
    void stopsTheStartOnAUsageOutsideTheFormOfTheContract() throws IOException {
        GatewayConfig config = config(Map.of(ARGOS + "Fiche.model", "local:7b"), Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().generationRoutes(config, adapter()));
        assertTrue(refusal.getMessage().contains("argos"), refusal.getMessage());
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
        return factory.ollama(config, factory.modelProfile(config), new ObjectMapper());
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
