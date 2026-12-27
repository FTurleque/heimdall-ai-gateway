package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jboss.logging.Logger;

/** HTTP side of the vector operation. Logs outcomes, never texts, vectors nor tokens. */
@Path("/v1/vectors")
public class VectorResource {

    /** Bound the contract publishes for the body. */
    static final int MAX_BODY_BYTES = 262_144;

    private static final Logger LOG = Logger.getLogger(VectorResource.class);

    private final EmbedUseCase useCase;
    private final ObjectMapper json;
    private final RequestIntake intake;
    /** Published profile in the log line of a batch, empty when the policy names a model. */
    private final String profile;

    public VectorResource(EmbedUseCase useCase, ObjectMapper json, RequestMetrics metrics) {
        this.useCase = useCase;
        this.json = json;
        this.intake = new RequestIntake(LOG, metrics, EmbedUseCase.OPERATION, "");
        this.profile = useCase.profile().map(served -> " profile=" + served.id() + " version=" + served.version()).orElse("");
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @RunOnVirtualThread
    public Response embed(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing, byte[] body) {
        return intake.receive(authorization, routing, useCase::authorize, request -> embed(request, body));
    }

    private Response embed(RequestIntake.Accepted request, byte[] body) throws InterruptedException {
        EmbedUseCase.Embedding embedding = useCase.execute(request.client(), texts(body), request.receivedAtNanos());
        intake.ended(request.recognised(), "texts=" + embedding.vectors().size() + " dimension=" + embedding.signature().dimension()
                + " signature=" + embedding.signature().id() + profile, RequestMetrics.OK,
                RequestIntake.durations(embedding.queued(), embedding.engine()));
        return Response.ok(result(request.id(), embedding))
                .header("Server-Timing", HttpSupport.serverTiming(embedding.queued(), embedding.engine()))
                .build();
    }

    /** Accepted body: {@code texts}, a list of strings. Any other property refuses the request, whatever it names. */
    private List<String> texts(byte[] body) {
        JsonNode root = HttpSupport.jsonObject(json, body, MAX_BODY_BYTES);
        if (root.size() != 1 || !root.path("texts").isArray()) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        List<String> texts = new ArrayList<>();
        for (JsonNode text : root.get("texts")) {
            if (!text.isTextual()) {
                throw new GatewayFailure(Code.INVALID_INPUT);
            }
            texts.add(text.textValue());
        }
        return texts;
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
