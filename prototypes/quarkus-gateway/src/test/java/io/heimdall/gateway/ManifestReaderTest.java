package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.EngineVersion;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ModelProfile.Qualification;
import io.heimdall.gateway.domain.ProfileStatus;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.domain.VectorProfile;
import io.heimdall.gateway.watchtower.ManifestReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A profile manifest declares its prompt strategy (PRS-01) and its identity (PID-01 to PID-03, PID-06), or the service refuses it at load time. */
class ManifestReaderTest {

    private static final String VALID = """
            schema_version: 1
            id: essai-embedded
            version: 0.1.0
            status: experimental
            runtime:
              provider: ollama
              model_name: essai-embedded:0.1.0
              digest_prefix: 0a109f422b47
              minimum_version: 0.31.2
            prompt_strategy: EMBEDDED
            generation:
              temperature: 0
              num_ctx: 8192
              num_predict: 512
            """;

    private static final String EMBEDDING = """
            schema_version: 1
            id: essai-vecteurs
            version: 0.1.0
            status: experimental
            type: embedding
            runtime:
              provider: ollama
              model_name: embed:latest
              digest_prefix: 0a109f422b47
              minimum_version: 0.31.2
            vector_dimension: 768
            """;
    private static final Path CONTRACT = Path.of("src/test/resources/contract/valid/embedding-sans-generation.yaml");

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
        assertEquals(new ModelProfile("essai-embedded", "0.1.0", "essai-embedded:0.1.0", new RuntimeRule(PromptStrategy.EMBEDDED, 8192, 512),
                Optional.of(new Qualification(ProfileStatus.EXPERIMENTAL, Optional.of("0a109f422b47"), EngineVersion.parse("0.31.2")))),
                profile);
        assertEquals(profile, ManifestReader.readServed(manifest(VALID)));
        assertEquals(PromptStrategy.INJECTED,
                ManifestReader.read(manifest(VALID.replace("EMBEDDED\n", "INJECTED\n"))).runtime().strategy());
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
        refused(VALID.replace("\nversion: 0.1.0", "\nversion:"), "version");
        refused(VALID.replace("num_ctx: 8192", "num_ctx: huit"), "generation.num_ctx");
        refused(VALID.replace("num_predict: 512", "num_predict: -1"), "generation.num_predict");
        refused(VALID.replace("num_predict: 512", "num_predict: 0"), "generation.num_predict");
        refused(VALID.replace("num_ctx: 8192", "num_ctx: 0"), "generation.num_ctx");
        refused(VALID.replace("num_predict: 512", "num_predict: 9000"), "generation");
    }

    @Test
    void PID_01_refusesAMissingOrUnknownStatus() throws IOException {
        refused(VALID.replace("status: experimental\n", ""), "status");
        for (String value : new String[] {"inconnu", "Experimental", "", "[experimental]", "1"}) {
            refused(VALID.replace("status: experimental", "status: " + value), "status");
        }
        for (ProfileStatus status : ProfileStatus.values()) {
            assertEquals(status, read(VALID.replace("experimental", status.label())).status());
        }
    }

    @Test
    void PID_02_readsTheWholeDigestBeforeThePrefix() throws IOException {
        String whole = "790764642607e3a30ba2b10eca18548e944e8a23073ee3f3e947efcf3c45e59f";
        assertEquals(Optional.of(whole), read(VALID.replace("  digest_prefix:", "  full_digest: " + whole + "\n  digest_prefix:")).runtimeDigest());
        assertEquals(Optional.of(whole), read(VALID.replace("digest_prefix: 0a109f422b47", "full_digest: " + whole)).runtimeDigest());
        assertEquals(Optional.of("0a109f422b47"), read(VALID.replace("  digest_prefix:", "  full_digest: null\n  digest_prefix:")).runtimeDigest());
    }

    @Test
    void PID_02_refusesAMalformedDigestAndNamesIt() throws IOException {
        for (String value : new String[] {"0a109f422b4", "\"\"", "0A109F422B47", "0a109f422b4g", "sha256:0a109f422b47", "[0a109f422b47]",
            "123456789012", "0a109f422b47".repeat(6)}) {
            refused(VALID.replace("digest_prefix: 0a109f422b47", "digest_prefix: " + value), "runtime.digest_prefix");
        }
        for (String value : new String[] {"0a109f422b47", "\"\"", "1"}) {
            refused(VALID.replace("  digest_prefix:", "  full_digest: " + value + "\n  digest_prefix:"), "runtime.full_digest");
        }
    }

    /** The common contract with Watchtower accepts such a manifest; a route does not serve it. */
    @Test
    void PID_02_S3_refusesToServeAManifestWithoutADigest() throws IOException {
        for (String declared : new String[] {"", "  digest_prefix: null\n"}) {
            Path file = manifest(VALID.replace("  digest_prefix: 0a109f422b47\n", declared));
            assertEquals(Optional.empty(), ManifestReader.read(file).qualification().orElseThrow().runtimeDigest());
            assertEquals(ManifestReader.MANIFEST_INVALID + ": runtime.digest_prefix",
                    assertThrows(IllegalStateException.class, () -> ManifestReader.readServed(file)).getMessage());
        }
    }

    @Test
    void PID_03_refusesAMalformedMinimumVersionAndReadsAnAbsentOne() throws IOException {
        for (String value : new String[] {"0.31", "31", "récente", "\"\"", "[0.31.2]", "0.31.2 beta"}) {
            refused(VALID.replace("minimum_version: 0.31.2", "minimum_version: " + value), "runtime.minimum_version");
        }
        assertEquals(Optional.empty(), read(VALID.replace("  minimum_version: 0.31.2\n", "")).minimumEngineVersion());
        assertEquals(Optional.empty(), read(VALID.replace("minimum_version: 0.31.2", "minimum_version: null")).minimumEngineVersion());
    }

    @Test
    void PID_06_S1_S2_keepsTheVersionAsWrittenWithOrWithoutQuotes() throws IOException {
        for (String written : List.of("1.10", "1.0", "2", "010", "1_0", "0x1F", "1e3", "True", "0.1.0", "1.10-rc.1")) {
            for (String form : List.of(written, '"' + written + '"', "'" + written + "'", written + "  # reviewed")) {
                assertEquals(written, ManifestReader.read(manifest(VALID.replace("\nversion: 0.1.0", "\nversion: " + form))).version(), form);
                assertEquals(written, ManifestReader.readServedEmbedding(manifest(EMBEDDING.replace("\nversion: 0.1.0", "\nversion: " + form))).version(), form);
            }
        }
    }

    /** Only the field of the root names the profile, wherever it stands and in the first document only. */
    @Test
    void PID_06_readsTheVersionOfTheRootOnly() throws IOException {
        String moved = VALID.replace("\nversion: 0.1.0", "") + "notes:\n  version: 3.30\n";
        refused(moved, "version");
        assertEquals("1.10", ManifestReader.read(manifest(moved + "version: 1.10\n---\nversion: 2.20\n")).version());
    }

    @Test
    void PID_06_S3_refusesAVersionThatIsNotAScalarAndNamesIt() throws IOException {
        for (String value : List.of("[1.10]", "{a: 1.10}", "null", "~", "", "\"\"", "\"1.10 beta\"")) {
            refused(VALID.replace("\nversion: 0.1.0", "\nversion: " + value), "version");
            refusedEmbedding(EMBEDDING.replace("\nversion: 0.1.0", "\nversion: " + value), "version");
        }
    }

    /** A name holds no sign: a version YAML would read as a number is judged as written too. */
    @Test
    void PID_06_refusesASignInAVersionWithOrWithoutQuotesAndNamesTheField() throws IOException {
        for (String signed : List.of("+1.0", "1e+3")) {
            for (String form : List.of(signed, '"' + signed + '"')) {
                refused(VALID.replace("\nversion: 0.1.0", "\nversion: " + form), "version");
                refusedEmbedding(EMBEDDING.replace("\nversion: 0.1.0", "\nversion: " + form), "version");
            }
        }
    }

    private Qualification read(String content) throws IOException {
        return ManifestReader.read(manifest(content)).qualification().orElseThrow();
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

    private void refusedEmbedding(String content, String field) throws IOException {
        Path file = manifest(content);
        assertEquals(ManifestReader.MANIFEST_INVALID + ": " + field,
                assertThrows(IllegalStateException.class, () -> ManifestReader.readServedEmbedding(file), content).getMessage());
    }

    @Test
    void VEC_11_readsAnEmbeddingProfileWithoutStrategyNorBounds() throws IOException {
        VectorProfile expected = new VectorProfile("essai-vecteurs", "0.1.0", "embed:latest", 768,
                new Qualification(ProfileStatus.EXPERIMENTAL, Optional.of("0a109f422b47"), EngineVersion.parse("0.31.2")));
        assertEquals(expected, ManifestReader.readServedEmbedding(manifest(EMBEDDING)));
        assertEquals(expected, ManifestReader.readServedEmbedding(manifest(EMBEDDING + "prompt_strategy: BOTH\ngeneration: 1\n")));
    }

    /** Case of the contract set without a digest: accepted by the common reading, not served. */
    @Test
    void VEC_11_VEC_12_S2_acceptsTheEmbeddingCaseOfTheContractSetButDoesNotServeIt() {
        VectorProfile profile = ManifestReader.readEmbedding(CONTRACT);
        assertEquals(768, profile.dimension());
        assertEquals(Optional.empty(), profile.qualification().runtimeDigest());
        assertEquals(ManifestReader.MANIFEST_INVALID + ": runtime.digest_prefix",
                assertThrows(IllegalStateException.class, () -> ManifestReader.readServedEmbedding(CONTRACT)).getMessage());
        assertEquals(ManifestReader.MANIFEST_INVALID + ": type",
                assertThrows(IllegalStateException.class, () -> ManifestReader.read(CONTRACT)).getMessage());
    }

    @Test
    void VEC_11_S4_refusesAMissingOrMeaninglessDimension() throws IOException {
        refusedEmbedding(EMBEDDING.replace("vector_dimension: 768\n", ""), "vector_dimension");
        for (String value : new String[] {"0", "-1", "768.5", "\"768\"", "null", "[768]", "3000000000"}) {
            refusedEmbedding(EMBEDDING.replace("vector_dimension: 768", "vector_dimension: " + value), "vector_dimension");
        }
        assertEquals(1, ManifestReader.readServedEmbedding(manifest(EMBEDDING.replace("768", "1"))).dimension());
    }

    @Test
    void VEC_11_S2_refusesAnotherTypeForTheVectorsAndAnEmbeddingProfileForATextRoute() throws IOException {
        refusedEmbedding(EMBEDDING.replace("type: embedding\n", ""), "type, embedding expected");
        for (String value : new String[] {"generation", "Embedding", "[embedding]"}) {
            refusedEmbedding(EMBEDDING.replace("type: embedding", "type: " + value), "type, embedding expected");
        }
        refused(VALID + "type: embedding\n", "type");
        assertEquals("essai-embedded", ManifestReader.read(manifest(VALID + "type: generation\n")).id());
    }

    @Test
    void VEC_12_refusesAnEmbeddingProfileWithoutItsCommonFields() throws IOException {
        refusedEmbedding(EMBEDDING.replace("schema_version: 1", "schema_version: 2"), "schema_version");
        refusedEmbedding(EMBEDDING.replace("provider: ollama", "provider: remote"), "runtime.provider");
        refusedEmbedding(EMBEDDING.replace("id: essai-vecteurs\n", ""), "id");
        refusedEmbedding(EMBEDDING.replace("status: experimental", "status: inconnu"), "status");
        refusedEmbedding(EMBEDDING.replace("  model_name: embed:latest\n", ""), "runtime.model_name");
        refusedEmbedding(EMBEDDING.replace("digest_prefix: 0a109f422b47", "digest_prefix: 0a10"), "runtime.digest_prefix");
        refusedEmbedding(EMBEDDING.replace("minimum_version: 0.31.2", "minimum_version: 0.31"), "runtime.minimum_version");
    }

    @Test
    void readsThePublishedManifestOfAlfred() throws IOException {
        Path alfred = Path.of("src/test/resources/profiles/alfred-0.1.1.yaml");
        ModelProfile profile = ManifestReader.read(alfred);
        assertEquals("jarvis-alfred:0.1.1", profile.model());
        assertEquals(PromptStrategy.EMBEDDED, profile.runtime().strategy());
        assertTrue(profile.runtime().contextTokens() > profile.runtime().outputTokens());
        assertEquals(new Qualification(ProfileStatus.EXPERIMENTAL, Optional.of("c9742c11f5ec"), EngineVersion.parse("0.31.2")),
                profile.qualification().orElseThrow());
    }
}
