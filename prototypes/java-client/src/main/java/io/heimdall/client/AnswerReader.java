package io.heimdall.client;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Reads the bodies of one answer. A property the contract requires and the body lacks, or gives in another form, makes an
 * {@link UnexpectedAnswer}; a property the client does not know is ignored.
 */
final class AnswerReader {

    static final String PROFILE = "Heimdall-Profile";
    static final String RETRY_AFTER = "Retry-After";

    private static final int TOO_LARGE_STATUS = 413;
    private static final Pattern PROFILE_NAME = Pattern.compile("[^@\\s]{1,200}@[^@\\s]{1,200}");
    private static final Pattern SECONDS = Pattern.compile("[1-9]\\d{0,3}");
    private static final int HOUR = 3600;

    private final ObjectReader json;
    private final int status;

    AnswerReader(ObjectMapper json, int status) {
        this.json = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.status = status;
    }

    TextAnswer text(byte[] body, String property, Optional<String> profile) {
        JsonNode root = object(body);
        return new TextAnswer(requestId(root), string(root, property), profile(profile));
    }

    StructuredAnswer structured(byte[] body, Optional<String> profile) {
        JsonNode root = object(body);
        JsonNode output = required(root, "output");
        if (!output.isObject()) {
            throw unexpected();
        }
        return new StructuredAnswer(requestId(root), output, profile(profile));
    }

    /**
     * @param count number of texts sent: another number of vectors would shift them against the texts
     * @throws SpaceMismatch when the signature is not the expected one, before any vector is read
     */
    Vectors vectors(byte[] body, int count, ExpectedSpace expected) {
        JsonNode root = object(body);
        VectorSignature signature = signature(required(root, "signature"));
        expected.require(signature.id());
        List<double[]> vectors = list(root, "vectors", vector -> vector(vector, signature.dimension()));
        if (vectors.size() != count) {
            throw unexpected();
        }
        return new Vectors(requestId(root), signature, vectors);
    }

    OperationStates states(byte[] body) {
        JsonNode root = object(body);
        return new OperationStates(ready(root, "summary"), ready(root, "vectors"), ready(root, "generation"));
    }

    Metrics metrics(byte[] body) {
        JsonNode root = object(body);
        return new Metrics(instant(root, "since"),
                list(root, "requests", entry -> new Metrics.RequestCount(string(entry, "client"), string(entry, "operation"),
                        string(entry, "outcome"), count(entry, "count"))),
                list(root, "admitted", entry -> new Metrics.AdmittedLoad(string(entry, "client"), string(entry, "operation"),
                        count(entry, "count"), count(entry, "queuedMs"), count(entry, "engineMs"))));
    }

    String fragment(String data) {
        return string(object(bytes(data)), "text");
    }

    UUID done(String data) {
        return requestId(object(bytes(data)));
    }

    /** What an answer other than a result means: a code of the contract, or an answer this client does not know. */
    HeimdallException failure(byte[] body, Optional<String> retryAfter) {
        // The server that cuts a body sent in pieces answers 413 without a body.
        if (status == TOO_LARGE_STATUS && body.length == 0) {
            return new HeimdallRefusal(ErrorCode.TOO_LARGE, null, null, null);
        }
        JsonNode root = object(body);
        ErrorCode code = ErrorCode.of(root.path("code").asText()).orElseThrow(this::unexpected);
        JsonNode textIndex = root.path("textIndex");
        return new HeimdallRefusal(code, uuid(root.path("requestId").asText()).orElse(null),
                textIndex.isInt() && textIndex.intValue() >= 0 ? textIndex.intValue() : null,
                code == ErrorCode.QUOTA_EXHAUSTED ? retryAfter.flatMap(AnswerReader::seconds).orElse(null) : null);
    }

    /** What the final error event of a stream means. */
    HeimdallException failure(String data) {
        return failure(bytes(data), Optional.empty());
    }

    UnexpectedAnswer unexpected() {
        return new UnexpectedAnswer(status);
    }

    /** Name of a published profile, empty for a header that is absent or in another form: it may end in a journal. */
    static Optional<String> profile(Optional<String> header) {
        return header.filter(value -> PROFILE_NAME.matcher(value).matches());
    }

    private static Optional<Duration> seconds(String header) {
        return Optional.of(header).filter(value -> SECONDS.matcher(value).matches()).map(Integer::parseInt)
                .filter(seconds -> seconds <= HOUR).map(Duration::ofSeconds);
    }

    private static byte[] bytes(String data) {
        return data.getBytes(StandardCharsets.UTF_8);
    }

    private JsonNode object(byte[] body) {
        try {
            JsonNode root = json.readTree(body);
            if (root.isObject()) {
                return root;
            }
        } catch (IOException e) {
            // The cause is left out: its message quotes the body.
            throw unexpected();
        }
        throw unexpected();
    }

    private JsonNode required(JsonNode parent, String property) {
        JsonNode value = parent.get(property);
        if (value == null) {
            throw unexpected();
        }
        return value;
    }

    private String string(JsonNode parent, String property) {
        JsonNode value = required(parent, property);
        if (!value.isTextual() || value.textValue().isEmpty()) {
            throw unexpected();
        }
        return value.textValue();
    }

    private long count(JsonNode parent, String property) {
        JsonNode value = required(parent, property);
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 0) {
            throw unexpected();
        }
        return value.longValue();
    }

    private int integer(JsonNode parent, String property) {
        JsonNode value = required(parent, property);
        if (!value.isInt()) {
            throw unexpected();
        }
        return value.intValue();
    }

    private <T> List<T> list(JsonNode parent, String property, Function<JsonNode, T> entry) {
        JsonNode values = required(parent, property);
        if (!values.isArray()) {
            throw unexpected();
        }
        List<T> list = new ArrayList<>(values.size());
        values.forEach(value -> list.add(entry.apply(value)));
        return list;
    }

    private VectorSignature signature(JsonNode node) {
        VectorSignature signature = new VectorSignature(string(node, "id"), integer(node, "format"), string(node, "model"),
                integer(node, "dimension"), string(node, "normalization"), string(node, "preparation"), string(node, "engine"));
        // The identifier goes in a message: any other content stops here.
        if (!ExpectedSpace.isIdentifier(signature.id())) {
            throw unexpected();
        }
        return signature;
    }

    private double[] vector(JsonNode values, int dimension) {
        if (!values.isArray() || values.size() != dimension || values.isEmpty()) {
            throw unexpected();
        }
        double[] vector = new double[dimension];
        for (int i = 0; i < dimension; i++) {
            JsonNode value = values.get(i);
            if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
                throw unexpected();
            }
            vector[i] = value.doubleValue();
        }
        return vector;
    }

    private boolean ready(JsonNode root, String operation) {
        return switch (string(root, operation)) {
            case "ready" -> true;
            case "unavailable" -> false;
            default -> throw unexpected();
        };
    }

    private Instant instant(JsonNode root, String property) {
        try {
            return OffsetDateTime.parse(string(root, property)).toInstant();
        } catch (DateTimeException e) {
            throw unexpected();
        }
    }

    private UUID requestId(JsonNode root) {
        return uuid(string(root, "requestId")).orElseThrow(this::unexpected);
    }

    private static Optional<UUID> uuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            // Another form is no identifier: the caller decides whether it needs one.
            return Optional.empty();
        }
    }
}
