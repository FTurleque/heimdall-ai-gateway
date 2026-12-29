package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Bodies recorded under {@code src/test/resources/reference/}, compared with the one call {@link FakeEngine} received. */
final class ReferenceBodies {

    private static final ObjectMapper JSON = new ObjectMapper();

    private ReferenceBodies() {
    }

    /**
     * Compares the objects field by field: the order of JSON keys carries no meaning for the engine. On a difference, writes
     * the body received under {@code target/} so that a reviewer can compare both.
     */
    static void assertReceived(String name) throws IOException {
        JsonNode actual = JSON.readTree(FakeEngine.get("body"));
        JsonNode expected = read(name);
        if (!actual.equals(expected)) {
            Path written = Path.of("target", "reference-received", name);
            Files.createDirectories(written.getParent());
            Files.writeString(written, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(actual) + "\n", StandardCharsets.UTF_8);
        }
        assertEquals(expected, actual, "engine body of " + name + " (received copy under target/reference-received/)");
        assertEquals(1, FakeEngine.calls(), name);
    }

    /** Same comparison, then byte by byte: the fields come in the order of the reference. */
    static void assertReceivedExactly(String name) throws IOException {
        assertReceived(name);
        assertEquals(JSON.writeValueAsString(read(name)), FakeEngine.get("body"), name);
    }

    private static JsonNode read(String name) throws IOException {
        Path reference = Path.of("src/test/resources/reference", name);
        return Files.exists(reference) ? JSON.readTree(Files.readString(reference, StandardCharsets.UTF_8)) : null;
    }
}
