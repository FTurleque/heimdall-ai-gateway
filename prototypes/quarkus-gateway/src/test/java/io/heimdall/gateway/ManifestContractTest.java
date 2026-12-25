package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.watchtower.ManifestReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Common cases of the contract set of JARVIS Watchtower (PID-04): the reader gives the verdict and the field at fault that
 * every consumer gives. {@code contract/ORIGINE.md} names the commit the copy comes from.
 */
class ManifestContractTest {

    private static final Path SET = Path.of("src/test/resources/contract");
    private static final String ACCEPTED = "accepted";
    private static final String REFUSED = "refused";

    /** @param field field at fault of a refused case, empty for an accepted one */
    record Case(String file, String verdict, String field) {

        @Override
        public String toString() {
            return file;
        }
    }

    @TempDir
    Path folder;

    static Stream<Case> common() throws IOException {
        return common(SET).stream();
    }

    @ParameterizedTest
    @MethodSource("common")
    void PID_04_S1_givesTheVerdictAndTheFieldOfEachCommonCase(Case expected) {
        check(SET, expected);
    }

    @Test
    void PID_04_S1_holdsAcceptedAndRefusedCases() throws IOException {
        List<String> verdicts = common(SET).stream().map(Case::verdict).toList();
        assertTrue(verdicts.contains(ACCEPTED) && verdicts.contains(REFUSED), verdicts::toString);
    }

    @Test
    void PID_04_S2_failsOnAnotherVerdictOrAnotherFieldAndNamesTheFile() {
        for (Case diverging : List.of(new Case("valid/generation-embedded.yaml", REFUSED, "id"), new Case("invalid/id-absent.yaml", ACCEPTED, ""),
                new Case("invalid/id-absent.yaml", REFUSED, "version"))) {
            String message = assertThrows(AssertionError.class, () -> check(SET, diverging)).getMessage();
            assertTrue(message.contains(diverging.file()), message);
        }
    }

    @Test
    void PID_04_S3_failsOnAnAbsentSetOrOneWithoutACommonCase() throws IOException {
        assertThrows(IOException.class, () -> common(folder));
        for (String cases : List.of("{}", "{\"cases\":[]}", "{\"cases\":[{\"file\":\"a.yaml\",\"verdict\":\"refused\",\"scope\":\"watchtower\"}]}")) {
            Files.writeString(folder.resolve("cases.json"), cases);
            assertThrows(AssertionError.class, () -> common(folder), cases);
        }
    }

    /** @throws AssertionError for a set without any common case: nothing read is no success */
    private static List<Case> common(Path set) throws IOException {
        JsonNode root = new ObjectMapper().readTree(Files.readAllBytes(set.resolve("cases.json")));
        List<Case> cases = new ArrayList<>();
        for (JsonNode entry : root.path("cases")) {
            if ("common".equals(entry.path("scope").asText())) {
                cases.add(new Case(entry.path("file").asText(), entry.path("verdict").asText(), entry.path("field").asText()));
            }
        }
        assertTrue(!cases.isEmpty(), "no common case in " + set);
        return cases;
    }

    private static void check(Path set, Case expected) {
        Path manifest = set.resolve(expected.file());
        assertTrue(Files.isRegularFile(manifest), () -> expected.file() + " is missing");
        String verdict = ACCEPTED;
        String field = "";
        try {
            ManifestReader.read(manifest);
        } catch (IllegalStateException refusal) {
            verdict = REFUSED;
            field = refusal.getMessage().substring((ManifestReader.MANIFEST_INVALID + ": ").length());
        }
        assertEquals(expected.verdict() + " " + expected.field(), verdict + " " + field, expected.file());
    }
}
