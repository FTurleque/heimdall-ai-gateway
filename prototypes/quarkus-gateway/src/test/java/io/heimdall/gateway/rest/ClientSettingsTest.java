package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.Recognised;
import io.heimdall.gateway.domain.TokenRank;
import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Share of each application, from the shipped configuration and the settings of the operator (ISO-01, ISO-03), its tokens (JET-01, JET-03, JET-05, JET-06) and its operations (CFG-02). */
class ClientSettingsTest {

    private static final Map<String, String> CLIENTS = Map.of("heimdall.clients.argos.token", "fictif-argos-fictif-argos-fictif-argos",
            "heimdall.clients.argos.operations", "summary", "heimdall.clients.minos.token", "fictif-minos-fictif-minos-fictif-minos",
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
    void refusesTheAliasThatStandsForNoApplicationAndNamesItsKey() throws IOException {
        GatewayConfig config = config(Map.of("heimdall.clients.unknown.token", "fictif-reserve-fictif-reserve-fictif-reserve"), Map.of());
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new GatewayFactory().clientPolicy(config));
        assertTrue(refusal.getMessage().contains("heimdall.clients.unknown"), refusal.getMessage());
        assertFalse(refusal.getMessage().contains("fictif"), refusal.getMessage());
    }

    @Test
    void refusesAMeaninglessCommonValueThatEveryApplicationReplaces() throws IOException {
        GatewayConfig config = config(Map.of("heimdall.admission.hourly-quota", "0", "heimdall.clients.argos.hourly-quota", "1",
                "heimdall.clients.minos.hourly-quota", "1"), Map.of());
        assertThrows(IllegalStateException.class, () -> new GatewayFactory().clientPolicy(config));
    }

    @Test
    void JET_01_recognisesAnApplicationByItsTokenAndByItsNextOne() throws IOException {
        ClientPolicy policy = policy(Map.of("heimdall.clients.argos.next-token", "fictif-argos-suivant-fictif-argos-suivant"));
        Recognised current = policy.authorize("fictif-argos-fictif-argos-fictif-argos", "summary");
        Recognised next = policy.authorize("fictif-argos-suivant-fictif-argos-suivant", "summary");
        assertEquals(TokenRank.CURRENT, current.rank());
        assertEquals(TokenRank.NEXT, next.rank());
        assertEquals(current.client(), next.client());
    }

    @Test
    void JET_01_readsTheNextTokenFromAVariable() throws IOException {
        GatewayConfig config = config(Map.of(), Map.of("HEIMDALL_CLIENTS_ARGOS_NEXT_TOKEN", "fictif-argos-suivant-fictif-argos-suivant"));
        assertEquals(TokenRank.NEXT, new GatewayFactory().clientPolicy(config).authorize("fictif-argos-suivant-fictif-argos-suivant", "summary").rank());
    }

    @ParameterizedTest
    @CsvSource({"heimdall.clients.argos.next-token,heimdall.clients.minos.token,fictif-minos-fictif-minos-fictif-minos",
            "heimdall.clients.argos.next-token,heimdall.clients.argos.token,fictif-argos-fictif-argos-fictif-argos",
            "heimdall.clients.minos.token,heimdall.clients.argos.token,fictif-argos-fictif-argos-fictif-argos"})
    void JET_03_refusesARepeatedTokenAndNamesBothKeys(String key, String holder, String value) {
        String message = refusal(Map.of(key, value));
        assertTrue(message.contains(key) && message.contains(holder), message);
        assertFalse(message.contains("fictif"), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void JET_03_refusesABlankNextTokenAndNamesItsKey(String blank) {
        String message = refusal(Map.of("heimdall.clients.argos.next-token", blank));
        assertTrue(message.contains("heimdall.clients.argos.next-token"), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {"${VARIABLE_ABSENTE}", "fictif-${VARIABLE_ABSENTE}"})
    void JET_03_S4_refusesANextTokenThatDoesNotResolveAndNamesItsKey(String unresolved) {
        String message = refusal(Map.of("heimdall.clients.argos.next-token", unresolved));
        assertTrue(message.contains("heimdall.clients.argos.next-token"), message);
        assertFalse(message.contains("fictif"), message);
    }

    @Test
    void JET_03_S4_acceptsANextTokenThatResolves() throws IOException {
        GatewayConfig config = config(Map.of("heimdall.clients.argos.next-token", "${VARIABLE_FICTIVE}"),
                Map.of("VARIABLE_FICTIVE", "fictif-argos-suivant-fictif-argos-suivant"));
        assertEquals(TokenRank.NEXT, new GatewayFactory().clientPolicy(config).authorize("fictif-argos-suivant-fictif-argos-suivant", "summary").rank());
    }

    @Test
    void JET_03_S3_acceptsDistinctTokensForThreeApplications() {
        assertDoesNotThrow(() -> policy(Map.of("heimdall.clients.argos.next-token", "fictif-argos-suivant-fictif-argos-suivant",
                "heimdall.clients.minos.next-token", "fictif-minos-suivant-fictif-minos-suivant",
                "heimdall.clients.jarvis.token", "fictif-jarvis-fictif-jarvis-fictif-jarvis",
                "heimdall.clients.jarvis.next-token", "fictif-jarvis-suivant-fictif-jarvis-suivant")));
    }

    @Test
    void JET_05_S1_S3_refusesATokenBelowTheLeastLengthAndNamesItsKeyOnly() {
        for (String key : List.of("heimdall.clients.argos.token", "heimdall.clients.argos.next-token")) {
            String message = refusal(Map.of(key, "fictif-".repeat(5).substring(0, 31)));
            assertEquals(key + " holds less than 32 characters", message);
        }
    }

    /** A space at the end of a line of the file belongs to the value. */
    @Test
    void JET_06_S1_S2_S4_refusesATokenWithACharacterOutsideVisibleAsciiAndNamesItsKeyOnly() {
        for (String key : List.of("heimdall.clients.argos.token", "heimdall.clients.argos.next-token")) {
            for (String added : List.of(" ", "\t", "\u00e9", "\u00a0")) {
                assertEquals(key + " holds a character that is not visible ASCII", refusal(Map.of(key, "fictif-".repeat(6) + added)));
            }
        }
    }

    @Test
    void CFG_02_S1_refusesAnUnknownOperationAndNamesItWithTheKeyOfTheApplication() {
        for (String unknown : List.of("sumary", "Summary", "none", " vectors")) {
            String message = refusal(Map.of("heimdall.clients.argos.operations", "summary," + unknown));
            assertTrue(message.startsWith("heimdall.clients.argos.operations: ") && message.contains('"' + unknown + '"'), message);
        }
    }

    @Test
    void CFG_02_S2_grantsEveryOperationOffered() throws IOException {
        ClientPolicy policy = policy(Map.of("heimdall.clients.argos.operations", "summary,vectors,generation,metrics"));
        for (String operation : List.of("summary", "vectors", "generation", "metrics")) {
            assertEquals("argos", policy.authorize("fictif-argos-fictif-argos-fictif-argos", operation).client().alias());
        }
    }

    @Test
    void CFG_02_S3_grantsNothingToAnApplicationWithoutTheKey() throws IOException {
        ClientPolicy policy = policy(Map.of("heimdall.clients.jarvis.token", "fictif-jarvis-fictif-jarvis-fictif-jarvis"));
        for (String operation : List.of("summary", "vectors", "generation", "metrics", "none")) {
            GatewayFailure refusal = assertThrows(GatewayFailure.class, () -> policy.authorize("fictif-jarvis-fictif-jarvis-fictif-jarvis", operation));
            assertEquals(GatewayFailure.Code.FORBIDDEN, refusal.code());
        }
    }

    /** Read as an absent key, a list that says nothing would silently take every right of the application. */
    @ParameterizedTest
    @ValueSource(strings = {"", ",", "${VARIABLE_ABSENTE}"})
    void CFG_02_refusesAKeyThatNamesNoOperation(String nothing) {
        assertEquals("heimdall.clients.argos.operations names no operation", refusal(Map.of("heimdall.clients.argos.operations", nothing)));
    }

    private static ClientPolicy policy(Map<String, String> settings) throws IOException {
        return new GatewayFactory().clientPolicy(config(settings, Map.of()));
    }

    private static String refusal(Map<String, String> settings) {
        return assertThrows(IllegalStateException.class, () -> policy(settings)).getMessage();
    }

    private static ClientLimits limits(Map<String, String> settings, Map<String, String> variables, String alias) throws IOException {
        String operation = alias.equals("argos") ? "summary" : "vectors";
        return new GatewayFactory().clientPolicy(config(settings, variables)).authorize(String.join("-", Collections.nCopies(3, "fictif-" + alias)), operation).client().limits();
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
