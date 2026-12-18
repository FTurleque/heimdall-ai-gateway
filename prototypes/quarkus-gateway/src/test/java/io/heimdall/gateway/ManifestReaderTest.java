package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.watchtower.ManifestReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** PRS-01: a profile manifest declares its prompt strategy, or the service refuses it at load time. */
class ManifestReaderTest {

    private static final String VALID = """
            schema_version: 1
            id: essai-embedded
            version: 0.1.0
            runtime:
              provider: ollama
              model_name: essai-embedded:0.1.0
            prompt_strategy: EMBEDDED
            generation:
              temperature: 0
              num_ctx: 8192
              num_predict: 512
            """;

    @TempDir
    Path folder;

    private Path manifest(String content) throws IOException {
        return Files.writeString(folder.resolve("manifest.yaml"), content, StandardCharsets.UTF_8);
    }

    private void refused(String content, String field) throws IOException {
        Path file = manifest(content);
        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> ManifestReader.read(file), content);
        assertEquals(ManifestReader.MANIFEST_INVALID + ": " + field, refusal.getMessage());
    }

    @Test
    void readsTheFieldsTheServiceNeeds() throws IOException {
        ModelProfile profile = ManifestReader.read(manifest(VALID));
        assertEquals(new ModelProfile("essai-embedded", "0.1.0", "essai-embedded:0.1.0", PromptStrategy.EMBEDDED, 8192, 512),
                profile);
        assertEquals(PromptStrategy.INJECTED,
                ManifestReader.read(manifest(VALID.replace("EMBEDDED\n", "INJECTED\n"))).strategy());
    }

    @Test
    void refusesAMissingStrategy() throws IOException {
        refused(VALID.replace("prompt_strategy: EMBEDDED\n", ""), "prompt_strategy");
    }

    @Test
    void refusesAnUnknownStrategy() throws IOException {
        for (String value : new String[] {"BOTH", "embedded", "EMBEDDED,INJECTED", "", "[EMBEDDED]", "1"}) {
            refused(VALID.replace("prompt_strategy: EMBEDDED", "prompt_strategy: " + value), "prompt_strategy");
        }
    }

    @Test
    void refusesAManifestWithoutItsRuntimeOrBounds() throws IOException {
        refused(VALID.replace("schema_version: 1", "schema_version: 2"), "schema_version");
        refused(VALID.replace("provider: ollama", "provider: remote"), "runtime.provider");
        refused(VALID.replace("  model_name: essai-embedded:0.1.0\n", ""), "runtime.model_name");
        refused(VALID.replace("id: essai-embedded", "id: \"essai\\nfaux\""), "id");
        refused(VALID.replace("version: 0.1.0", "version:"), "version");
        refused(VALID.replace("num_ctx: 8192", "num_ctx: huit"), "generation.num_ctx");
        refused(VALID.replace("num_predict: 512", "num_predict: -1"), "generation.num_predict");
        refused(VALID.replace("num_predict: 512", "num_predict: 0"), "generation.num_predict");
        refused(VALID.replace("num_ctx: 8192", "num_ctx: 0"), "generation.num_ctx");
        refused(VALID.replace("num_predict: 512", "num_predict: 9000"), "generation");
    }

    @Test
    void refusesAnUnreadableOrOversizedFile() throws IOException {
        refused("id: [non fermé", "file");
        refused("- une\n- liste\n", "file");
        refused(VALID + "prompt_strategy: INJECTED\n", "file");
        refused(VALID + "notes: \"" + "x".repeat(ManifestReader.MAX_BYTES) + "\"\n", "file");
        String padding = "x".repeat(ManifestReader.MAX_BYTES - VALID.length() - "notes: \"\"\n".length());
        Path largest = manifest(VALID + "notes: \"" + padding + "\"\n");
        assertEquals(ManifestReader.MAX_BYTES, Files.size(largest));
        assertEquals("essai-embedded", ManifestReader.read(largest).id(), "a manifest of the largest size is read");
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> ManifestReader.read(folder.resolve("absent.yaml")));
        assertEquals(ManifestReader.MANIFEST_INVALID + ": file", missing.getMessage());
    }

    @Test
    void refusesANestingDeeperThanTheLimit() throws IOException {
        assertEquals("essai-embedded", ManifestReader.read(manifest(VALID + nested(ManifestReader.MAX_DEPTH))).id(),
                "a nesting at the limit is read");
        refused(VALID + nested(ManifestReader.MAX_DEPTH + 1), "file");
        refused(VALID + nested(200), "file");
    }

    @Test
    void refusesAnchorsAndAliases() throws IOException {
        refused(VALID.replace("id: essai-embedded", "id: &name essai-embedded"), "file");
        refused(VALID.replace("version: 0.1.0", "version: *name").replace("id: essai-embedded", "id: &name essai-embedded"),
                "file");
        refused(VALID + "notes: &list [a, b]\nmore: *list\n", "file");
    }

    /** Keys that nest mappings from the root one down to the deepest, {@code levels} mappings in all. */
    private static String nested(int levels) {
        StringBuilder text = new StringBuilder();
        for (int level = 1; level < levels; level++) {
            text.append("  ".repeat(level - 1)).append("n").append(level).append(":\n");
        }
        return text.append("  ".repeat(Math.max(0, levels - 1))).append("leaf: 1\n").toString();
    }

    @Test
    void readsThePublishedManifestOfAlfred() throws IOException {
        Path alfred = Path.of("src/test/resources/profiles/alfred-0.1.1.yaml");
        ModelProfile profile = ManifestReader.read(alfred);
        assertEquals("jarvis-alfred:0.1.1", profile.model());
        assertEquals(PromptStrategy.EMBEDDED, profile.strategy());
        assertTrue(profile.contextTokens() > profile.outputTokens());
    }
}
