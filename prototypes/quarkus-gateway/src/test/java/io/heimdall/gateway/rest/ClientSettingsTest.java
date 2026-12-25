package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.ClientLimits;
import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Share of each application, from the shipped configuration and the settings of the operator (ISO-01, ISO-03). */
class ClientSettingsTest {

    private static final Map<String, String> CLIENTS = Map.of("heimdall.clients.argos.token", "fictif-argos",
            "heimdall.clients.argos.operations", "summary", "heimdall.clients.minos.token", "fictif-minos",
            "heimdall.clients.minos.operations", "vectors");

    @Test
    void givesTheCommonShareToAnApplicationWithoutSettings() throws IOException {
        assertEquals(new ClientLimits(4, 600), limits(Map.of(), Map.of(), "argos"));
    }

    @Test
    void replacesEachValueForOneApplicationOnly() throws IOException {
        Map<String, String> own = Map.of("heimdall.clients.minos.queued", "2");
        assertEquals(new ClientLimits(2, 600), limits(own, Map.of(), "minos"));
        assertEquals(new ClientLimits(4, 600), limits(own, Map.of(), "argos"));
        assertEquals(new ClientLimits(4, 5000), limits(Map.of("heimdall.clients.minos.hourly-quota", "5000"), Map.of(), "minos"));
    }

    @Test
    void replacesTheCommonShareForEveryApplicationWithoutItsOwn() throws IOException {
        Map<String, String> common = Map.of("heimdall.admission.queued", "1", "heimdall.admission.hourly-quota", "10",
                "heimdall.clients.minos.hourly-quota", "20");
        assertEquals(new ClientLimits(1, 10), limits(common, Map.of(), "argos"));
        assertEquals(new ClientLimits(1, 20), limits(common, Map.of(), "minos"));
    }

    @Test
    void readsTheSettingsOfAnApplicationFromVariables() throws IOException {
        Map<String, String> variables = Map.of("HEIMDALL_CLIENTS_ARGOS_QUEUED", "3", "HEIMDALL_CLIENTS_ARGOS_HOURLY_QUOTA", "50");
        assertEquals(new ClientLimits(3, 50), limits(Map.of(), variables, "argos"));
    }

    @ParameterizedTest
    @CsvSource({"heimdall.admission.queued,-1", "heimdall.admission.hourly-quota,0", "heimdall.clients.argos.queued,-1",
            "heimdall.clients.argos.hourly-quota,0"})
    void refusesAMeaninglessValueAndNamesIt(String key, String value) throws IOException {
        GatewayConfig config = config(Map.of(key, value), Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().clientPolicy(config));
        assertTrue(refusal.getMessage().contains(key), refusal.getMessage());
    }

    @Test
    void refusesAMeaninglessCommonValueThatEveryApplicationReplaces() throws IOException {
        GatewayConfig config = config(Map.of("heimdall.admission.hourly-quota", "0", "heimdall.clients.argos.hourly-quota", "1",
                "heimdall.clients.minos.hourly-quota", "1"), Map.of());
        assertThrows(IllegalStateException.class, () -> new GatewayFactory().clientPolicy(config));
    }

    private static ClientLimits limits(Map<String, String> settings, Map<String, String> variables, String alias) throws IOException {
        String operation = alias.equals("argos") ? "summary" : "vectors";
        return new GatewayFactory().clientPolicy(config(settings, variables)).authorize("fictif-" + alias, operation).limits();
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
