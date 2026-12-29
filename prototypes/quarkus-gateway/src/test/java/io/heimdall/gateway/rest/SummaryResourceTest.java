package io.heimdall.gateway.rest;

import static io.heimdall.gateway.rest.Reception.bytes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.PromptStrategy;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Body, refusals and answer of a summary, without a server nor an engine. */
class SummaryResourceTest {

    private static final String SCHEMA = "{\"type\":\"object\"}";

    private final Reception reception = new Reception(Operations.SUMMARY);
    private final LocalEngine engine = new LocalEngine();

    @Test
    void servesASummaryAndCountsIt() {
        Response response = summarize(bytes("{\"text\":\"Texte.\"}"));
        assertEquals(200, response.getStatus());
        Map<?, ?> body = assertInstanceOf(Map.class, response.getEntity());
        assertEquals("Résumé.", body.get("summary"));
        assertEquals(2, body.size());
        assertTrue(body.containsKey("requestId"));
        assertTrue(response.getHeaderString("Server-Timing").matches(Reception.TIMING), response.getHeaderString("Server-Timing"));
        assertNull(response.getHeaderString("Heimdall-Profile"));
        assertEquals(List.of("Texte."), engine.texts);
        assertEquals(List.of("argos summary OK 1"), reception.outcomes());
    }

    @Test
    void servesAnObjectFollowingASchemaAndNamesTheProfile() {
        ModelProfile profile = TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null);
        Response response = resource(profile).summarize(Reception.AUTHORIZATION, Fakes.openConnection(),
                bytes("{\"text\":\"Texte.\",\"responseSchema\":" + SCHEMA + "}"));
        assertEquals(Map.of("type", "object"), assertInstanceOf(Map.class, response.getEntity()).get("output"));
        assertEquals("essai@0.1.0", response.getHeaderString("Heimdall-Profile"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"text\":1}", "{\"text\":\" \"}", "{\"text\":\"a\",\"model\":\"b\"}", "{\"responseSchema\":" + SCHEMA + "}",
        "{\"text\":\"a\",\"responseSchema\":" + SCHEMA + ",\"model\":\"b\"}", "{\"text\":\"a\",\"responseSchema\":null}", "[]", "?"})
    void refusesAnyOtherBodyWithoutInference(String body) {
        refused(400, Code.INVALID_INPUT, bytes(body));
    }

    @Test
    void boundsTheBodyAndTheSchema() {
        assertEquals(200, summarize(Reception.padded("{\"text\":\"a\"}", SummaryResource.MAX_BODY_BYTES)).getStatus());
        engine.texts.clear();
        refused(413, Code.TOO_LARGE, Reception.padded("{\"text\":\"a\"}", SummaryResource.MAX_BODY_BYTES + 1));
        assertEquals(200, summarize(withSchemaOf(SummaryResource.MAX_SCHEMA_BYTES)).getStatus());
        engine.texts.clear();
        refused(400, Code.INVALID_INPUT, withSchemaOf(SummaryResource.MAX_SCHEMA_BYTES + 1));
    }

    @Test
    void refusesAnUnknownTokenBeforeTheBody() {
        assertEquals(401, resource(ModelProfile.base("local:7b", 8_192, 400)).summarize("Bearer autre", Fakes.openConnection(), bytes("?")).getStatus());
        assertEquals(List.of("unknown summary UNAUTHENTICATED 1"), reception.outcomes());
    }

    private void refused(int status, Code code, byte[] body) {
        Response response = summarize(body);
        assertEquals(status, response.getStatus());
        assertEquals(code, assertInstanceOf(Map.class, response.getEntity()).get("code"));
        assertEquals(List.of(), engine.texts);
    }

    /** Body whose schema takes {@code size} bytes: its only property has a long name. */
    private static byte[] withSchemaOf(int size) {
        String before = "{\"type\":\"object\",\"properties\":{\"";
        String after = "\":{\"type\":\"string\"}}}";
        return bytes("{\"text\":\"a\",\"responseSchema\":" + before + "p".repeat(size - before.length() - after.length()) + after + "}");
    }

    private Response summarize(byte[] body) {
        return resource(ModelProfile.base("local:7b", 8_192, 400)).summarize(Reception.AUTHORIZATION, Fakes.openConnection(), body);
    }

    private SummaryResource resource(ModelProfile profile) {
        return new SummaryResource(new SummarizeUseCase(reception.clients, reception.admitter, engine), new ObjectMapper(), profile, reception.metrics);
    }
}
