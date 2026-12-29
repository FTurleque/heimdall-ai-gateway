package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.OutputSchema;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OutputSchemaTest {

    private static final Map<String, Object> TEXT = Map.of("type", "string");

    private static Map<String, Object> object(Map<String, Object> properties) {
        return Map.of("type", "object", "properties", properties);
    }

    private static void refused(Map<?, ?> definition) {
        GatewayFailure failure = assertThrows(GatewayFailure.class, () -> OutputSchema.of(definition), definition::toString);
        assertEquals(GatewayFailure.Code.INVALID_INPUT, failure.code());
    }

    @Test
    void acceptsTheShapesArgosSends() {
        OutputSchema.of(Map.of("type", "object", "properties", Map.of("resume", TEXT), "required", List.of("resume")));
        OutputSchema.of(Map.of("type", "object", "required", List.of("projets", "dateEffet"), "properties",
                Map.of("projets", Map.of("type", "array", "items", Map.of("type", "integer")),
                        "dateEffet", Map.of("type", "string", "format", "date"))));
    }

    @Test
    void refusesReferencesAndKeywordsOutsideTheSubset() {
        for (String keyword : List.of("$ref", "$id", "$schema", "$defs", "$dynamicRef", "definitions", "pattern", "allOf", "enum")) {
            refused(Map.of("type", "object", keyword, "http://example.invalid/schema.json"));
            refused(object(Map.of("a", Map.of("type", "string", keyword, "#/a"))));
        }
    }

    @Test
    void refusesMalformedSchemas() {
        refused(Map.of());
        refused(TEXT);
        refused(Map.of("type", List.of("object", "null")));
        refused(Map.of("type", "object", "items", TEXT));
        refused(Map.of("type", "object", "properties", List.of()));
        refused(Map.of("type", "object", "properties", Map.of("a", "string")));
        refused(object(Map.of("a", Map.of("type", "null"))));
        refused(object(Map.of("a", Map.of("type", "string", "required", List.of()))));
        refused(object(Map.of("a", Map.of("type", "string", "properties", Map.of()))));
        refused(object(Map.of("a", Map.of("type", "string", "format", "uri"))));
        refused(object(Map.of("a", Map.of("type", "integer", "format", "date"))));
        refused(Map.of("type", "object", "additionalProperties", TEXT));
        refused(Map.of("type", "object", "required", "a"));
        refused(Map.of("type", "object", "required", List.of("absent")));
    }

    @Test
    void refusesARequiredNameThatIsNotAString() {
        for (Object name : Arrays.asList(null, 1, true, List.of("a"), Map.of("a", "b"))) {
            List<Object> required = Arrays.asList("a", name);
            refused(Map.of("type", "object", "required", Collections.singletonList(name)));
            refused(Map.of("type", "object", "properties", Map.of("a", TEXT), "required", required));
            refused(Map.of("type", "object", "properties", new HashMap<>(Map.of("a", TEXT)), "required", required));
            refused(object(Map.of("b", Map.of("type", "object", "required", Collections.singletonList(name)))));
        }
    }

    @Test
    void refusesAKeywordWithoutAValue() {
        for (String keyword : List.of("type", "properties", "required", "items", "additionalProperties", "format")) {
            Map<String, Object> schema = new HashMap<>(Map.of("type", "object"));
            schema.put(keyword, null);
            refused(schema);
            Map<String, Object> nested = new HashMap<>(Map.of("type", "array"));
            nested.put(keyword, null);
            refused(object(Map.of("a", nested)));
        }
        Map<String, Object> unnamed = new HashMap<>(Map.of("type", "object"));
        unnamed.put(null, TEXT);
        refused(unnamed);
    }

    @Test
    void boundsTheDepth() {
        Map<String, Object> node = TEXT;
        for (int depth = 1; depth < OutputSchema.MAX_DEPTH; depth++) {
            node = object(Map.of("a", node));
        }
        OutputSchema.of(node);
        refused(object(Map.of("a", node)));
    }

    @Test
    void boundsTheDepthOfNestedItems() {
        Map<String, Object> node = TEXT;
        // The object at the top and the text at the bottom each take a level.
        for (int depth = 2; depth < OutputSchema.MAX_DEPTH; depth++) {
            node = Map.of("type", "array", "items", node);
        }
        OutputSchema.of(object(Map.of("a", node)));
        refused(object(Map.of("a", Map.of("type", "array", "items", node))));
    }

    /** Wherever the schema leaves a value free, a number JSON cannot write is refused all the same. */
    @Test
    void SCH_06_refusesANumberThatIsNotFiniteWhereverItStands() {
        OutputSchema schema = OutputSchema.of(object(Map.of("n", Map.of("type", "number"), "l", Map.of("type", "array"),
                "o", Map.of("type", "object"))));
        for (Object number : List.of(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN, Float.POSITIVE_INFINITY)) {
            for (Map<String, Object> answer : answersWith(number)) {
                assertFalse(schema.accepts(answer), answer::toString);
            }
        }
        for (Object number : List.of(Double.MAX_VALUE, -Double.MAX_VALUE, 0.0, 1, BigInteger.TEN.pow(400))) {
            for (Map<String, Object> answer : answersWith(number)) {
                assertTrue(schema.accepts(answer), answer::toString);
            }
        }
        assertTrue(schema.accepts(Collections.singletonMap("extra", null)));
    }

    /** The number as a declared property, in a list of free items, as an undeclared property and deep in a free object. */
    private static List<Map<String, Object>> answersWith(Object number) {
        return List.of(Map.of("n", number), Map.of("l", List.of(1, number)), Map.of("extra", number),
                Map.of("o", Map.of("free", List.of(Map.of("deep", number)))));
    }

    @Test
    void checksAnswersAgainstTheSchema() {
        OutputSchema schema = OutputSchema.of(Map.of("type", "object", "required", List.of("s"), "properties",
                Map.of("s", TEXT, "n", Map.of("type", "number"), "b", Map.of("type", "boolean"),
                        "i", Map.of("type", "array", "items", Map.of("type", "integer")), "l", Map.of("type", "array"),
                        "o", Map.of("type", "object", "additionalProperties", false, "properties", Map.of("k", TEXT)))));
        assertTrue(schema.accepts(Map.of("s", "x", "n", 1.5, "b", true, "i", List.of(1, 2L, BigInteger.TEN), "l", List.of("x", 1),
                "o", Map.of("k", "v"), "extra", 1)));
        for (Object wrong : List.of("x", List.of(), Map.of(), Map.of("s", 1), Map.of("s", "x", "n", "1"), Map.of("s", "x", "b", 1),
                Map.of("s", "x", "i", List.of(1.5)), Map.of("s", "x", "i", "1"), Map.of("s", "x", "o", Map.of("z", "v")),
                Map.of("s", "x", "o", Map.of("k", 1)))) {
            assertFalse(schema.accepts(wrong), wrong::toString);
        }
    }
}
