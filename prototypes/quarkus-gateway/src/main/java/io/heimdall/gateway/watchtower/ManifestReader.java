package io.heimdall.gateway.watchtower;

import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.heimdall.gateway.domain.EngineVersion;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ModelProfile.Qualification;
import io.heimdall.gateway.domain.ProfileStatus;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import io.heimdall.gateway.domain.VectorProfile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Optional;
import java.util.regex.Pattern;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.events.AliasEvent;
import org.yaml.snakeyaml.events.Event;
import org.yaml.snakeyaml.events.NodeEvent;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.reader.UnicodeReader;

/**
 * Reads the fields the service needs from a profile manifest published by JARVIS Watchtower (ARCH-005, ARCH-006,
 * ARCH-011, ARCH-013). A refusal names the field at fault, never a value of the file.
 */
public final class ManifestReader {

    /** Internal reason of a refused manifest; absent from the HTTP contract. */
    public static final String MANIFEST_INVALID = "MANIFEST_INVALID";
    /** Largest manifest read. A published manifest holds a few kilobytes. */
    public static final int MAX_BYTES = 64 * 1024;
    /** Deepest nesting of mappings and sequences read, the root mapping included. */
    public static final int MAX_DEPTH = 20;

    private static final int SCHEMA_VERSION = 1;
    private static final String VERSION = "version";
    private static final String PROVIDER = "ollama";
    /** Type of a profile that computes vectors and generates no text. */
    private static final String EMBEDDING = "embedding";
    /** Identifiers, versions and model names end up in logs: printable characters only. */
    private static final Pattern NAME = Pattern.compile("[\\p{Alnum}._:/-]{1,128}");
    private static final YAMLFactory FACTORY = YAMLFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(MAX_DEPTH).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
    private static final ObjectMapper YAML = new ObjectMapper(FACTORY);

    private ManifestReader() {
    }

    /**
     * Reads the manifest of a profile a route serves: it declares the digest of its runtime (PID-02).
     *
     * @throws IllegalStateException {@value #MANIFEST_INVALID} and the name of the field at fault
     */
    public static ModelProfile readServed(Path manifest) {
        ModelProfile profile = read(manifest);
        requireDigest(profile.qualification());
        return profile;
    }

    /**
     * Reads the manifest of the embedding profile the vector policy serves: it declares the digest of its runtime (VEC-12).
     *
     * @throws IllegalStateException {@value #MANIFEST_INVALID} and the name of the field at fault
     */
    public static VectorProfile readServedEmbedding(Path manifest) {
        VectorProfile profile = readEmbedding(manifest);
        requireDigest(Optional.of(profile.qualification()));
        return profile;
    }

    private static void requireDigest(Optional<Qualification> qualification) {
        if (qualification.flatMap(Qualification::runtimeDigest).isEmpty()) {
            throw invalid("runtime.digest_prefix");
        }
    }

    /**
     * Reads the manifest of a profile that generates text by the rules shared with Watchtower, which do not require a
     * digest. An embedding profile is refused, whatever other fields it declares.
     *
     * @throws IllegalStateException {@value #MANIFEST_INVALID} and the name of the field at fault
     */
    public static ModelProfile read(Path manifest) {
        JsonNode root = supported(manifest);
        Identity identity = Identity.of(root);
        if (EMBEDDING.equals(text(root.path("type")))) {
            throw invalid("type");
        }
        String model = model(root);
        PromptStrategy strategy = strategy(root.path("prompt_strategy"));
        int contextTokens = positive(root.path("generation").path("num_ctx"), "generation.num_ctx");
        int outputTokens = positive(root.path("generation").path("num_predict"), "generation.num_predict");
        Qualification qualification = qualification(root, identity);
        try {
            return new ModelProfile(identity.id(), identity.version(), model, new RuntimeRule(strategy, contextTokens, outputTokens),
                    Optional.of(qualification));
        } catch (IllegalArgumentException e) {
            throw invalid("generation");
        }
    }

    /**
     * Reads the manifest of an embedding profile, which declares a dimension and needs neither a prompt strategy nor token
     * bounds (VEC-11). A digest is not required.
     *
     * @throws IllegalStateException {@value #MANIFEST_INVALID} and the name of the field at fault
     */
    public static VectorProfile readEmbedding(Path manifest) {
        JsonNode root = supported(manifest);
        Identity identity = Identity.of(root);
        if (!EMBEDDING.equals(text(root.path("type")))) {
            throw invalid("type, " + EMBEDDING + " expected");
        }
        String model = model(root);
        int dimension = positive(root.path("vector_dimension"), "vector_dimension");
        return new VectorProfile(identity.id(), identity.version(), model, dimension, qualification(root, identity));
    }

    /** What names a profile, whatever its type. */
    private record Identity(String id, String version, ProfileStatus status) {

        static Identity of(JsonNode root) {
            return new Identity(name(root.path("id"), "id"), name(root.path(VERSION), VERSION),
                    ProfileStatus.of(root.path("status").textValue()).orElseThrow(() -> invalid("status")));
        }
    }

    private static String model(JsonNode root) {
        return name(root.path("runtime").path("model_name"), "runtime.model_name");
    }

    private static Qualification qualification(JsonNode root, Identity identity) {
        return new Qualification(identity.status(), digest(root.path("runtime")), minimumVersion(root.path("runtime")));
    }

    /** Parses a manifest whose format and engine the service supports. */
    private static JsonNode supported(Path manifest) {
        JsonNode root = parse(manifest);
        if (root.path("schema_version").asInt(-1) != SCHEMA_VERSION || !root.path("schema_version").isIntegralNumber()) {
            throw invalid("schema_version");
        }
        if (!PROVIDER.equals(text(root.path("runtime").path("provider")))) {
            throw invalid("runtime.provider");
        }
        return root;
    }

    private static JsonNode parse(Path manifest) {
        try {
            if (Files.size(manifest) > MAX_BYTES) {
                throw invalid("file");
            }
            byte[] content = Files.readAllBytes(manifest);
            requireNoAnchor(content);
            if (!(YAML.readTree(content) instanceof ObjectNode root)) {
                throw invalid("file");
            }
            if (text(root.path(VERSION)) != null) {
                root.put(VERSION, writtenVersion(content));
            }
            return root;
        } catch (IOException e) {
            throw invalid("file");
        }
    }

    /**
     * Refuses anchors and aliases. The parser does not expand an alias: it would read as the name of its anchor, a
     * value the manifest never wrote.
     */
    private static void requireNoAnchor(byte[] content) {
        try {
            for (Event event : new Yaml(new LoaderOptions()).parse(new UnicodeReader(new ByteArrayInputStream(content)))) {
                if (event instanceof AliasEvent || event instanceof NodeEvent node && node.getAnchor() != null) {
                    throw invalid("file");
                }
            }
        } catch (YAMLException e) {
            throw invalid("file");
        }
    }

    /** Version of the root as the manifest writes it: the parser reads {@code 1.10} as a number, without its last zero (PID-06). */
    private static String writtenVersion(byte[] content) {
        try {
            // Only the first document counts, as for the parser.
            Iterator<Node> documents = new Yaml(new LoaderOptions()).composeAll(new UnicodeReader(new ByteArrayInputStream(content))).iterator();
            if (documents.hasNext() && documents.next() instanceof MappingNode root) {
                for (NodeTuple field : root.getValue()) {
                    if (field.getKeyNode() instanceof ScalarNode key && VERSION.equals(key.getValue())
                            && field.getValueNode() instanceof ScalarNode version) {
                        return version.getValue();
                    }
                }
            }
        } catch (YAMLException e) {
            // Its message quotes the file: neither it nor the exception goes further.
            throw invalid(VERSION);
        }
        throw invalid(VERSION);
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

    /** Whole digest first, then its first characters. A present value of another form is refused: it would never match. */
    private static Optional<String> digest(JsonNode runtime) {
        String whole = optional(runtime.path("full_digest"), "runtime.full_digest");
        if (whole != null && !Qualification.isWholeDigest(whole)) {
            throw invalid("runtime.full_digest");
        }
        String prefix = optional(runtime.path("digest_prefix"), "runtime.digest_prefix");
        if (prefix != null && !Qualification.isDigest(prefix)) {
            throw invalid("runtime.digest_prefix");
        }
        return Optional.ofNullable(whole == null ? prefix : whole);
    }

    private static Optional<EngineVersion> minimumVersion(JsonNode runtime) {
        String declared = optional(runtime.path("minimum_version"), "runtime.minimum_version");
        if (declared == null) {
            return Optional.empty();
        }
        return Optional.of(EngineVersion.parse(declared).orElseThrow(() -> invalid("runtime.minimum_version")));
    }

    /** Text of an optional field, {@code null} when it is absent. A number is refused: YAML may have changed its digits. */
    private static String optional(JsonNode node, String field) {
        if (node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (!node.isTextual()) {
            throw invalid(field);
        }
        return node.textValue();
    }

    private static String name(JsonNode node, String field) {
        String value = text(node);
        if (value == null || !NAME.matcher(value).matches()) {
            throw invalid(field);
        }
        return value;
    }

    /** Text of a scalar, whatever its type, {@code null} for anything else. */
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
}
