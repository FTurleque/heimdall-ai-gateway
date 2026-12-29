package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Bounds and refusals common to the bodies of every operation. */
class HttpSupportTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @ParameterizedTest
    @CsvSource({"Bearer jeton,jeton", "Bearer  jeton,' jeton'", "bearer jeton,", "Basic jeton,", "jeton,", "Bearer,", ","})
    void readsTheTokenOfTheBearerSchemeOnly(String header, String token) {
        assertEquals(token, HttpSupport.bearer(header));
    }

    @Test
    void readsABodyOfExactlyTheLimitAndRefusesOneMoreByte() {
        byte[] body = "{\"a\":\"é\"}".getBytes(StandardCharsets.UTF_8);
        assertEquals("é", HttpSupport.jsonObject(JSON, body, body.length).path("a").asText());
        assertEquals(Code.TOO_LARGE, failure(() -> HttpSupport.jsonObject(JSON, body, body.length - 1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "?", "{", "[]", "1", "null", "\"a\"", "{} {}", "{}]"})
    void refusesABodyThatIsNotOneObject(String body) {
        assertEquals(Code.INVALID_INPUT, failure(() -> HttpSupport.jsonObject(JSON, body.getBytes(StandardCharsets.UTF_8), 100)));
    }

    @Test
    void boundsASchemaByItsSizeOnceSerialised() throws Exception {
        assertNull(HttpSupport.responseSchema(JSON, null));
        assertEquals("object", HttpSupport.responseSchema(JSON, schemaOf(HttpSupport.MAX_SCHEMA_BYTES)).definition().get("type"));
        JsonNode longer = schemaOf(HttpSupport.MAX_SCHEMA_BYTES + 1);
        assertEquals(Code.INVALID_INPUT, failure(() -> HttpSupport.responseSchema(JSON, longer)));
    }

    /** Schema of a given size once serialised: the blanks of its source do not count. */
    private static JsonNode schemaOf(int size) throws IOException {
        String before = "{\"type\":\"object\",\"properties\":{\"";
        String after = "\":{\"type\":\"string\"}}}";
        String source = before + "p".repeat(size - before.length() - after.length()) + after;
        return JSON.readTree(source.replace(",", " ,\n ").replace("}}}", " } } }"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "\"object\"", "{\"type\":\"array\"}", "{\"type\":\"object\",\"$ref\":\"#\"}"})
    void refusesASchemaOutsideTheAcceptedSubset(String schema) {
        assertEquals(Code.INVALID_INPUT, failure(() -> HttpSupport.responseSchema(JSON, JSON.readTree(schema))));
    }

    @Test
    void writesTheTwoPhasesInMilliseconds() {
        assertEquals("queue;dur=1.500, engine;dur=2000.000", HttpSupport.serverTiming(Duration.ofNanos(1_500_000), Duration.ofSeconds(2)));
    }

    private static Code failure(Executable call) {
        return assertThrows(GatewayFailure.class, call).code();
    }
}
