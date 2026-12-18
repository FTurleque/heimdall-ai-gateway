package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.SummaryFailure;
import io.heimdall.gateway.domain.SummaryFailure.Code;
import io.heimdall.gateway.domain.VectorSignature;
import io.smallrye.common.annotation.RunOnVirtualThread;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jboss.logging.Logger;

/** HTTP side of the vector operation. Logs outcomes, never texts, vectors nor tokens. */
@Path("/v1/vectors")
public class VectorResource {

    private static final Logger LOG = Logger.getLogger(VectorResource.class);
    private static final int MAX_BODY_BYTES = 262_144;

    private final EmbedUseCase useCase;
    private final ObjectMapper json;

    public VectorResource(EmbedUseCase useCase, ObjectMapper json) {
        this.useCase = useCase;
        this.json = json;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @RunOnVirtualThread
    public Response embed(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing, byte[] body) {
        long receivedAt = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        Client client = null;
        try (Cancellation cancellation = new Cancellation(routing)) {
            client = useCase.authorize(HttpSupport.bearer(authorization));
            EmbedUseCase.Embedding embedding = useCase.execute(texts(body), receivedAt);
            LOG.infof("vectors client=%s texts=%d dimension=%d signature=%s outcome=OK queued_ms=%d engine_ms=%d", client.alias(),
                    embedding.vectors().size(), embedding.signature().dimension(), embedding.signature().id(),
                    embedding.queued().toMillis(), embedding.engine().toMillis());
            return Response.ok(result(requestId, embedding))
                    .header("Server-Timing", HttpSupport.serverTiming(embedding.queued(), embedding.engine()))
                    .build();
        } catch (SummaryFailure failure) {
            LOG.infof("vectors client=%s outcome=%s", client == null ? "unknown" : client.alias(), failure.code());
            return FailureResponses.of(failure.code(), requestId, failure.textIndex());
        } catch (InterruptedException e) {
            LOG.infof("vectors client=%s outcome=CANCELLED", client == null ? "unknown" : client.alias());
            return Response.status(HttpSupport.CLIENT_CLOSED_REQUEST).build();
        }
    }

    /** Accepted body: {@code texts}, a list of strings. Any other property refuses the request, whatever it names. */
    private List<String> texts(byte[] body) {
        if (body.length > MAX_BODY_BYTES) {
            throw new SummaryFailure(Code.TOO_LARGE);
        }
        try {
            JsonNode root = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
            if (root != null && root.isObject() && root.size() == 1 && root.path("texts").isArray()) {
                List<String> texts = new ArrayList<>();
                for (JsonNode text : root.get("texts")) {
                    if (!text.isTextual()) {
                        throw new SummaryFailure(Code.INVALID_INPUT);
                    }
                    texts.add(text.textValue());
                }
                return texts;
            }
        } catch (IOException e) {
            LOG.debug("Unreadable JSON body");
        }
        throw new SummaryFailure(Code.INVALID_INPUT);
    }

    private static Map<String, Object> result(UUID requestId, EmbedUseCase.Embedding embedding) {
        VectorSignature signature = embedding.signature();
        Map<String, Object> published = new LinkedHashMap<>();
        published.put("id", signature.id());
        published.put("format", signature.format());
        published.put("model", signature.model());
        published.put("dimension", signature.dimension());
        published.put("normalization", signature.normalization());
        published.put("preparation", signature.preparation());
        published.put("engine", signature.engine());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requestId", requestId);
        result.put("signature", published);
        result.put("vectors", embedding.vectors());
        return result;
    }
}
