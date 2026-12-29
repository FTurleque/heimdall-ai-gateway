package io.heimdall.gateway.rest;

import static io.heimdall.gateway.rest.Reception.bytes;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.TestLoads;
import io.heimdall.gateway.TestProfiles;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.domain.EmbeddingPort;
import io.heimdall.gateway.domain.EngineIdentity;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelLoad;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.VectorPolicy;
import io.heimdall.gateway.domain.VectorSignature;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Body, refusals and answer of a batch of texts, without a server nor an engine. */
class VectorResourceTest {

    private static final String DIGEST = "sha256:" + TestProfiles.DIGEST;

    /** Engine that keeps the batches it receives, and gives the same unit vector to every text. */
    private static final class RecordingEngine implements EmbeddingPort {
        private final List<List<String>> batches = new ArrayList<>();

        @Override
        public EngineIdentity identity(Duration remaining) {
            return new EngineIdentity("ollama", "0.32.0", DIGEST);
        }

        @Override
        public boolean holdsModel(Duration remaining) {
            return true;
        }

        @Override
        public ModelLoad modelLoad() {
            return TestLoads.IN_MEMORY;
        }

        @Override
        public List<List<Double>> embed(List<String> texts, Duration remaining) {
            batches.add(texts);
            return texts.stream().map(text -> List.of(1.0, 0.0)).toList();
        }
    }

    private final Reception reception = new Reception(Operations.VECTORS);
    private final RecordingEngine engine = new RecordingEngine();
    private final VectorResource resource = new VectorResource(new EmbedUseCase(reception.clients, reception.admitter,
            Optional.of(new EmbedUseCase.Engine(VectorPolicy.base("vecteurs", "0.32.0", Set.of()), engine))), new ObjectMapper(), reception.metrics);

    @Test
    void servesABatchWithTheSignatureOfItsSpaceAndCountsIt() {
        Response response = embed(bytes("{\"texts\":[\"un\",\"deux\"]}"));
        assertEquals(200, response.getStatus());
        Map<?, ?> body = assertInstanceOf(Map.class, response.getEntity());
        assertEquals(Set.of("requestId", "signature", "vectors"), body.keySet());
        assertEquals(List.of(List.of(1.0, 0.0), List.of(1.0, 0.0)), body.get("vectors"));
        VectorSignature signature = VectorSignature.of(DIGEST, 2, "ollama/0.32.0");
        assertEquals(Map.of("id", signature.id(), "format", signature.format(), "model", signature.model(), "dimension", 2, "normalization",
                signature.normalization(), "preparation", signature.preparation(), "engine", "ollama/0.32.0"), body.get("signature"));
        assertTrue(response.getHeaderString("Server-Timing").matches(Reception.TIMING), response.getHeaderString("Server-Timing"));
        assertEquals(List.of(List.of("un", "deux")), engine.batches);
        assertEquals(List.of("argos vectors OK 1"), reception.outcomes());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"texts\":\"a\"}", "{\"texts\":[]}", "{\"texts\":[1]}", "{\"texts\":[\"a\",null]}", "{\"texts\":[\"a\"],\"model\":\"b\"}",
        "{\"model\":\"b\"}", "[]", "?"})
    void refusesAnyOtherBodyWithoutInference(String body) {
        refused(400, Code.INVALID_INPUT, bytes(body));
    }

    @Test
    void boundsTheBody() {
        String body = "{\"texts\":[\"a\"]}";
        assertEquals(200, embed(Reception.padded(body, VectorResource.MAX_BODY_BYTES)).getStatus());
        engine.batches.clear();
        refused(413, Code.TOO_LARGE, Reception.padded(body, VectorResource.MAX_BODY_BYTES + 1));
    }

    private void refused(int status, Code code, byte[] body) {
        Response response = embed(body);
        assertEquals(status, response.getStatus());
        assertEquals(code, assertInstanceOf(Map.class, response.getEntity()).get("code"));
        assertEquals(List.of(), engine.batches);
    }

    private Response embed(byte[] body) {
        return resource.embed(Reception.AUTHORIZATION, Fakes.openConnection(), body);
    }
}
