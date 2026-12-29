package io.heimdall.gateway.domain;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JSON schema a client asks the answer to follow. It is untrusted input: only a closed set of keywords is accepted,
 * so that no reference, pattern or unbounded nesting reaches the engine.
 *
 * @param definition accepted schema, safe to hand to the engine
 */
public record OutputSchema(Map<?, ?> definition) {

    /** Deepest nesting of schema nodes, the root included. */
    public static final int MAX_DEPTH = 5;

    public OutputSchema {
        definition = Map.copyOf(definition);
    }

    private static final Set<String> KEYWORDS = Set.of("type", "properties", "required", "items", "additionalProperties", "format");
    private static final Set<String> TYPES = Set.of("object", "array", "string", "integer", "number", "boolean");

    /**
     * Accepts a schema whose root is an object.
     *
     * @throws GatewayFailure INVALID_INPUT for anything outside the accepted subset
     */
    public static OutputSchema of(Map<?, ?> definition) {
        check(definition, 1);
        require("object".equals(definition.get("type")));
        return new OutputSchema(definition);
    }

    /**
     * Tells whether a decoded answer follows the schema and can be written as JSON again. {@code format} is an annotation
     * and is not asserted.
     */
    public boolean accepts(Object value) {
        return finite(value) && follows(definition, value);
    }

    /** A number too large for a double decodes as an infinity, even where the schema leaves the value free (SCH-06). */
    private static boolean finite(Object value) {
        return switch (value) {
            case Double number -> Double.isFinite(number);
            case Float number -> Float.isFinite(number);
            case Map<?, ?> object -> object.values().stream().allMatch(OutputSchema::finite);
            case List<?> array -> array.stream().allMatch(OutputSchema::finite);
            case null, default -> true;
        };
    }

    private static void check(Object node, int depth) {
        require(depth <= MAX_DEPTH && node instanceof Map<?, ?>);
        Map<?, ?> schema = (Map<?, ?>) node;
        require(schema.keySet().stream().allMatch(keyword -> keyword instanceof String && KEYWORDS.contains(keyword)));
        require(schema.get("type") instanceof String type && TYPES.contains(type));
        boolean object = "object".equals(schema.get("type"));
        require(object || !schema.containsKey("properties") && !schema.containsKey("required")
                && !schema.containsKey("additionalProperties"));
        require("array".equals(schema.get("type")) || !schema.containsKey("items"));
        require(!schema.containsKey("format") || "string".equals(schema.get("type")) && "date".equals(schema.get("format")));
        require(!schema.containsKey("additionalProperties") || schema.get("additionalProperties") instanceof Boolean);
        Object properties = schema.containsKey("properties") ? schema.get("properties") : Map.of();
        require(properties instanceof Map<?, ?>);
        ((Map<?, ?>) properties).values().forEach(property -> check(property, depth + 1));
        Object required = schema.containsKey("required") ? schema.get("required") : List.of();
        require(required instanceof List<?> names
                && names.stream().allMatch(name -> name instanceof String && ((Map<?, ?>) properties).containsKey(name)));
        if (schema.containsKey("items")) {
            check(schema.get("items"), depth + 1);
        }
    }

    private static boolean follows(Map<?, ?> schema, Object value) {
        return switch ((String) schema.get("type")) {
            case "object" -> value instanceof Map<?, ?> object && followsObject(schema, object);
            case "array" -> value instanceof List<?> array
                    && (!(schema.get("items") instanceof Map<?, ?> items) || array.stream().allMatch(item -> follows(items, item)));
            case "string" -> value instanceof String;
            case "integer" -> value instanceof Integer || value instanceof Long || value instanceof BigInteger;
            case "number" -> value instanceof Number;
            case "boolean" -> value instanceof Boolean;
            default -> false;
        };
    }

    private static boolean followsObject(Map<?, ?> schema, Map<?, ?> object) {
        Map<?, ?> properties = schema.get("properties") instanceof Map<?, ?> declared ? declared : Map.of();
        if (schema.get("required") instanceof List<?> names && !object.keySet().containsAll(names)) {
            return false;
        }
        boolean closed = Boolean.FALSE.equals(schema.get("additionalProperties"));
        return object.entrySet().stream().allMatch(entry -> properties.get(entry.getKey()) instanceof Map<?, ?> property
                ? follows(property, entry.getValue())
                : !closed);
    }

    private static void require(boolean accepted) {
        if (!accepted) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
    }
}
