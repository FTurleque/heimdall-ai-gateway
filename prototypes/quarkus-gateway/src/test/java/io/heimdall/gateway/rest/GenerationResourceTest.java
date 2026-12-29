package io.heimdall.gateway.rest;

import static io.heimdall.gateway.rest.Reception.bytes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.TestRoutes;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.FragmentSink;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.ModelLoading;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.StreamEnd;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.sse.OutboundSseEvent;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jboss.resteasy.reactive.server.jaxrs.SseImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Body, refusals and answers of a generation, whole or in events, without a server nor an engine. */
@Timeout(10)
class GenerationResourceTest {

    private static final Duration PATIENCE = Duration.ofSeconds(5);
    private static final String BASE = "{\"usage\":\"fiche\",\"instruction\":\"Consigne.\",\"text\":\"Texte.\"}";
    private static final String PUBLISHED = "{\"usage\":\"integre\",\"text\":\"Texte.\"}";
    private static final String BEFORE_MESSAGES = "{\"usage\":\"fiche\",\"instruction\":\"Consigne.\",\"messages\":";

    /** Engine that keeps the requests it receives. */
    private static final class RecordingEngine implements GenerationPort {
        private final List<GenerationRequest> requests = new CopyOnWriteArrayList<>();

        @Override
        public Answer generate(GenerationRoute route, GenerationRequest request, Duration remaining, ModelLoading loading) {
            requests.add(request);
            return request.schema() == null ? new Answer.Text("Sortie.") : new Answer.Structured(Map.of("a", 1));
        }

        @Override
        public StreamEnd stream(GenerationRoute route, GenerationRequest request, Duration remaining, ModelLoading loading, FragmentSink sink) {
            requests.add(request);
            sink.accept("Sortie.");
            return StreamEnd.COMPLETE;
        }
    }

    private final Reception reception = new Reception(Operations.GENERATION);
    private final RecordingEngine engine = new RecordingEngine();
    private final GenerationRoutes routes = new GenerationRoutes(Map.of("argos", Map.of("fiche", TestRoutes.base("local:7b", 16_384, 400), "integre",
            GenerationRoute.of(TestProfiles.published("essai", "essai:0.1.0", PromptStrategy.EMBEDDED, 4_096, 256, null), PATIENCE, 4_000))));
    private final GenerationResource resource = new GenerationResource(new GenerateUseCase(reception.clients, routes, reception.admitter, engine),
            new ObjectMapper(), reception.metrics);
    private final Map<String, String> streamHeaders = new HashMap<>();

    @Test
    void servesATextAndCountsIt() {
        Response response = generate(BASE);
        assertEquals(200, response.getStatus());
        Map<?, ?> body = assertInstanceOf(Map.class, response.getEntity());
        assertEquals("Sortie.", body.get("text"));
        assertEquals(2, body.size());
        assertTrue(response.getHeaderString("Server-Timing").matches(Reception.TIMING), response.getHeaderString("Server-Timing"));
        assertNull(response.getHeaderString("Heimdall-Profile"));
        assertEquals(List.of(new GenerationRequest("fiche", "Consigne.", "Texte.", null)), engine.requests);
        assertEquals(List.of("argos generation OK 1"), reception.outcomes());
    }

    @Test
    void readsAConversationAndASchema() {
        Response response = generate(BEFORE_MESSAGES + "[{\"role\":\"user\",\"content\":\"Un\"},{\"role\":\"assistant\",\"content\":\"Deux\"},"
                + "{\"role\":\"user\",\"content\":\"Trois\"}],\"responseSchema\":{\"type\":\"object\"}}");
        assertEquals(Map.of("a", 1), assertInstanceOf(Map.class, response.getEntity()).get("output"));
        GenerationRequest received = engine.requests.getFirst();
        assertEquals(List.of(new ChatMessage("user", "Un"), new ChatMessage("assistant", "Deux"), new ChatMessage("user", "Trois")), received.messages());
        assertEquals("object", received.schema().definition().get("type"));
    }

    @Test
    void namesTheProfileThatServed() {
        assertEquals("essai@0.1.0", generate(PUBLISHED).getHeaderString("Heimdall-Profile"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"instruction\":\"a\",\"text\":\"b\"}", "{\"usage\":1,\"instruction\":\"a\",\"text\":\"b\"}",
        "{\"usage\":\"fiche\",\"instruction\":1,\"text\":\"b\"}", "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":1}",
        "{\"usage\":\"integre\",\"instruction\":1,\"text\":\"b\"}",
        "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":null}", "{\"usage\":\"fiche\",\"instruction\":\"a\"}",
        "{\"usage\":\"fiche\",\"instruction\":\"a\",\"text\":\"b\",\"model\":\"c\"}", "[]", "?", BEFORE_MESSAGES + "null}", BEFORE_MESSAGES + "\"Un\"}",
        BEFORE_MESSAGES + "[]}", BEFORE_MESSAGES + "[\"Un\"]}", BEFORE_MESSAGES + "[{\"role\":\"user\"}]}",
        BEFORE_MESSAGES + "[{\"role\":1,\"content\":\"Un\"}]}", BEFORE_MESSAGES + "[{\"role\":\"user\",\"content\":1}]}",
        BEFORE_MESSAGES + "[{\"role\":\"user\",\"content\":\"Un\",\"name\":\"a\"}]}"})
    void refusesAnyOtherBodyWithoutInference(String body) {
        Response response = generate(body);
        assertEquals(400, response.getStatus());
        assertEquals(Code.INVALID_INPUT, assertInstanceOf(Map.class, response.getEntity()).get("code"));
        assertEquals(400, refusedStream(body).getStatus());
        assertEquals(List.of(), engine.requests);
    }

    @Test
    void boundsTheBodyAndTheSchema() {
        assertEquals(200, generate(Reception.padded(BASE, GenerationResource.MAX_BODY_BYTES)).getStatus());
        assertEquals(413, generate(Reception.padded(BASE, GenerationResource.MAX_BODY_BYTES + 1)).getStatus());
        String longSchema = "{\"type\":\"object\",\"properties\":{\"" + "p".repeat(SummaryResource.MAX_SCHEMA_BYTES) + "\":{\"type\":\"string\"}}}";
        assertEquals(400, generate(BASE.replace("}", ",\"responseSchema\":" + longSchema + "}")).getStatus());
        assertEquals(1, engine.requests.size());
    }

    @Test
    void refusesAUsageTheServerDoesNotDeclare() {
        assertEquals(403, generate(BASE.replace("fiche", "autre")).getStatus());
        assertEquals(List.of(), engine.requests);
    }

    @Test
    void sendsAnOutputInEventsAndNamesTheProfileThatServed() {
        assertEquals(List.of("fragment", "done"), stream(BASE));
        assertEquals(Map.of(), streamHeaders);
        assertEquals(List.of("fragment", "done"), stream(PUBLISHED));
        assertEquals(Map.of("Heimdall-Profile", "essai@0.1.0"), streamHeaders);
        assertEquals(List.of("argos generation OK 2"), reception.outcomes());
    }

    @Test
    void refusesEventsAsAnOrdinaryAnswer() {
        Response refusal = refusedStream(BASE.replace("fiche", "autre"));
        assertEquals(403, refusal.getStatus());
        assertEquals(Code.FORBIDDEN, assertInstanceOf(Map.class, refusal.getEntity()).get("code"));
        assertEquals(List.of("argos generation FORBIDDEN 1"), reception.outcomes());
    }

    private Response generate(String body) {
        return generate(bytes(body));
    }

    private Response generate(byte[] body) {
        return resource.generate(Reception.AUTHORIZATION, Fakes.openConnection(), body);
    }

    /** Names of the events of a stream that opened. */
    private List<String> stream(String body) {
        return resource.stream(Reception.AUTHORIZATION, Fakes.openConnection(streamHeaders), SseImpl.INSTANCE, bytes(body)).collect().asList()
                .await().atMost(PATIENCE).stream().map(OutboundSseEvent::getName).toList();
    }

    private Response refusedStream(String body) {
        return assertThrows(WebApplicationException.class, () -> stream(body)).getResponse();
    }
}
