package io.heimdall.gateway.watchtower;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.yaml.snakeyaml.LoaderOptions;

/**
 * Reads the fields the service needs from a profile manifest published by JARVIS Watchtower (ARCH-005, ARCH-006). A
 * refusal names the field at fault, never a value of the file.
 */
public final class ManifestReader {

    /** Internal reason of a refused manifest; absent from the HTTP contract. */
    public static final String MANIFEST_INVALID = "MANIFEST_INVALID";
    /** Largest manifest read. A published manifest holds a few kilobytes. */
    public static final int MAX_BYTES = 64 * 1024;

    private static final int SCHEMA_VERSION = 1;
    private static final String PROVIDER = "ollama";
    /** Identifiers, versions and model names end up in logs: printable characters only. */
    private static final Pattern NAME = Pattern.compile("[\\p{Alnum}._:/-]{1,128}");
    private static final ObjectMapper YAML = new ObjectMapper(YAMLFactory.builder().loaderOptions(limits())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());

    private ManifestReader() {
    }

    /** @throws IllegalStateException {@value #MANIFEST_INVALID} and the name of the field at fault */
    public static ModelProfile read(Path manifest) {
        JsonNode root = parse(manifest);
        if (root.path("schema_version").asInt(-1) != SCHEMA_VERSION || !root.path("schema_version").isIntegralNumber()) {
            throw invalid("schema_version");
        }
        if (!PROVIDER.equals(text(root.path("runtime").path("provider")))) {
            throw invalid("runtime.provider");
        }
        String id = name(root.path("id"), "id");
        String version = name(root.path("version"), "version");
        String model = name(root.path("runtime").path("model_name"), "runtime.model_name");
        PromptStrategy strategy = strategy(root.path("prompt_strategy"));
        int contextTokens = positive(root.path("generation").path("num_ctx"), "generation.num_ctx");
        int outputTokens = positive(root.path("generation").path("num_predict"), "generation.num_predict");
        try {
            return new ModelProfile(id, version, model, strategy, contextTokens, outputTokens);
        } catch (IllegalArgumentException e) {
            throw invalid("generation");
        }
    }

    private static JsonNode parse(Path manifest) {
        try {
            if (Files.size(manifest) > MAX_BYTES) {
                throw invalid("file");
            }
            JsonNode root = YAML.readTree(Files.readAllBytes(manifest));
            if (root == null || !root.isObject()) {
                throw invalid("file");
            }
            return root;
        } catch (IOException e) {
            throw invalid("file");
        }
    }

    /** No default value: a manifest without its strategy would reproduce the silent replacement ARCH-005 forbids. */
    private static PromptStrategy strategy(JsonNode node) {
        String value = node.isTextual() ? node.textValue() : "";
        for (PromptStrategy strategy : PromptStrategy.values()) {
            if (strategy.name().equals(value)) {
                return strategy;
            }
        }
        throw invalid("prompt_strategy");
    }

    private static String name(JsonNode node, String field) {
        String value = text(node);
        if (value == null || !NAME.matcher(value).matches()) {
            throw invalid(field);
        }
        return value;
    }

    /** Scalar as written; YAML reads {@code 0.1} as a number, which still names a version. */
    private static String text(JsonNode node) {
        return node.isValueNode() && !node.isNull() ? node.asText() : null;
    }

    private static int positive(JsonNode node, String field) {
        if (!node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() <= 0) {
            throw invalid(field);
        }
        return node.intValue();
    }

    private static IllegalStateException invalid(String field) {
        return new IllegalStateException(MANIFEST_INVALID + ": " + field);
    }

    private static LoaderOptions limits() {
        LoaderOptions options = new LoaderOptions();
        options.setCodePointLimit(MAX_BYTES);
        options.setMaxAliasesForCollections(10);
        options.setNestingDepthLimit(20);
        return options;
    }
}
