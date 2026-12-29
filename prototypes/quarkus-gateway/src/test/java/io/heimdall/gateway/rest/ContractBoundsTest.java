package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.InputText;
import io.heimdall.gateway.domain.OutputCheck;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The bounds written in the resources and in the shipped configuration are those the contract publishes. */
class ContractBoundsTest {

    private static final Path CONTRACT = Path.of("..", "..", "docs", "api", "heimdall.yaml");
    /** Largest total time the trials on real engines give to a request. */
    private static final Duration LONGEST_INFERENCE = Duration.ofSeconds(180);
    private static final Pattern BYTES = Pattern.compile("(\\d+) octets");

    private static JsonNode contract;

    @BeforeAll
    static void read() throws IOException {
        contract = new YAMLMapper().readTree(CONTRACT.toFile());
    }

    @Test
    void boundsTheBodyOfASummaryAsPublished() {
        assertEquals(published("/paths/~1v1~1summaries/post"), SummaryResource.MAX_BODY_BYTES);
    }

    @Test
    void boundsTheResponseSchemaAsPublished() {
        assertEquals(published("/components/schemas/ResponseSchema"), HttpSupport.MAX_SCHEMA_BYTES);
    }

    @Test
    void boundsTheBodyOfABatchAsPublished() {
        assertEquals(published("/paths/~1v1~1vectors/post"), VectorResource.MAX_BODY_BYTES);
        assertEquals(published("/paths/~1v1~1vectors/post/responses/413"), VectorResource.MAX_BODY_BYTES);
    }

    @Test
    void boundsTheBodyOfAGenerationAsPublished() {
        assertEquals(published("/paths/~1v1~1generations/post"), GenerationResource.MAX_BODY_BYTES);
        assertEquals(published("/paths/~1v1~1generations/post/responses/413"), GenerationResource.MAX_BODY_BYTES);
    }

    @Test
    void GNR_01_boundsTheInstructionAndTheTextAsPublished() {
        JsonNode input = contract.at("/components/schemas/GenerationInput/properties");
        assertEquals(InputText.MAX_LENGTH, input.at("/instruction/maxLength").asInt());
        assertEquals(InputText.MAX_LENGTH, input.at("/text/maxLength").asInt());
    }

    /** One bound for a summary and for the usage that declares none; a usage raises its own only after its ceiling. */
    @Test
    void boundsTheCommonOutputAsPublishedAndAsShipped() throws IOException {
        assertEquals(OutputCheck.COMMON_OUTPUT_LENGTH, contract.at("/components/schemas/Result/properties/summary/maxLength").asInt());
        assertEquals(String.valueOf(OutputCheck.COMMON_OUTPUT_LENGTH), shipped().getProperty("heimdall.generation.max-output-length-ceiling"));
    }

    @Test
    void GNR_03_namesAUsageAsPublished() {
        JsonNode usage = contract.at("/components/schemas/GenerationInput/properties/usage");
        assertEquals(GenerationRoutes.MAX_USAGE_LENGTH, usage.path("maxLength").asInt());
        Pattern published = Pattern.compile(usage.path("pattern").asText());
        for (String name : new String[] {"a", "fiche-reglementaire", "a-1", "", "A", "a-", "-a", "a--b", "a b", "a:b", "é"}) {
            assertEquals(published.matcher(name).find(), GenerationRoutes.names(name), name);
        }
    }

    @Test
    void boundsTheServerByTheLargestBodyOfTheContract() throws IOException {
        int largest = Math.max(GenerationResource.MAX_BODY_BYTES, Math.max(SummaryResource.MAX_BODY_BYTES, VectorResource.MAX_BODY_BYTES));
        assertEquals(String.valueOf(largest), shipped().getProperty("quarkus.http.limits.max-body-size"));
    }

    @Test
    void keepsAConnectionLongerThanTheLongestInference() throws IOException {
        Duration idle = Duration.parse("PT" + shipped().getProperty("quarkus.http.idle-timeout"));
        assertTrue(idle.compareTo(LONGEST_INFERENCE) > 0, () -> "An idle delay of " + idle + " cuts an inference");
    }

    @Test
    void publishesEveryCodeTheGatewayGives() {
        Set<String> published = new TreeSet<>();
        contract.at("/components/schemas/ErrorCode/enum").forEach(code -> published.add(code.asText()));
        assertEquals(Arrays.stream(Code.values()).map(Enum::name).collect(Collectors.toCollection(TreeSet::new)), published);
    }

    @Test
    void shipsTheShareOfEachApplicationDecidedByARCH008() throws IOException {
        assertEquals("4", shipped().getProperty("heimdall.admission.queued"));
        assertEquals("600", shipped().getProperty("heimdall.admission.hourly-quota"));
    }

    /** Configuration of the gateway, without the values of the tests. */
    private static Properties shipped() throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(Path.of("src/main/resources/application.properties"))) {
            properties.load(reader);
        }
        return properties;
    }

    /** First size in bytes of a description. */
    private static int published(String pointer) {
        String description = contract.at(pointer).path("description").asText();
        Matcher size = BYTES.matcher(description);
        assertTrue(size.find(), () -> "No size in bytes at " + pointer);
        return Integer.parseInt(size.group(1));
    }
}
