package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.OutputSchema;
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
import java.util.Map;
import java.util.UUID;
import org.jboss.logging.Logger;

/** HTTP side of the summary operation. Logs outcomes, never contents nor tokens. */
@Path("/v1/summaries")
public class SummaryResource {

    /** Bound the contract publishes for the body. */
    static final int MAX_BODY_BYTES = 65_536;
    /** Bound the contract publishes for the response schema, once serialised. */
    static final int MAX_SCHEMA_BYTES = 4_096;

    private static final Logger LOG = Logger.getLogger(SummaryResource.class);

    private record Input(String text, OutputSchema schema) {
    }

    private final SummarizeUseCase useCase;
    private final ObjectMapper json;
    /** Model, version and prompt strategy of every request (PRS-05); identifiers only, never an instruction. */
    private final String model;
    private final ModelProfile profile;
    private final RequestIntake intake;

    public SummaryResource(SummarizeUseCase useCase, ObjectMapper json, ModelProfile profile, RequestMetrics metrics) {
        this.useCase = useCase;
        this.json = json;
        this.profile = profile;
        this.model = "profile=" + profile.id() + " version=" + profile.version() + " strategy=" + profile.strategy();
        this.intake = new RequestIntake(LOG, metrics, SummarizeUseCase.OPERATION, model);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @RunOnVirtualThread
    public Response summarize(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing, byte[] body) {
        return intake.receive(authorization, routing, useCase::authorize, request -> summarize(request, body));
    }

    private Response summarize(RequestIntake.Accepted request, byte[] body) throws InterruptedException {
        Input input = input(body);
        SummarizeUseCase.Summary summary = useCase.execute(request.client(), input.text(), input.schema(), request.receivedAtNanos());
        intake.ended(request.recognised(), model, RequestMetrics.OK, RequestIntake.durations(summary.queued(), summary.engine()));
        Response.ResponseBuilder response = Response.ok(result(request.id(), summary.answer()))
                .header("Server-Timing", HttpSupport.serverTiming(summary.queued(), summary.engine()));
        profile.label().ifPresent(label -> response.header(HttpSupport.PROFILE_HEADER, label));
        return response.build();
    }

    /** Accepted body: {@code text} and, optionally, {@code responseSchema}. Any other property refuses the request. */
    private Input input(byte[] body) {
        JsonNode root = HttpSupport.jsonObject(json, body, MAX_BODY_BYTES);
        if (!root.path("text").isTextual() || root.size() != (root.has("responseSchema") ? 2 : 1)) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        return new Input(root.get("text").textValue(),
                HttpSupport.responseSchema(json, root.get("responseSchema"), MAX_SCHEMA_BYTES));
    }

    private static Map<String, Object> result(UUID requestId, Answer answer) {
        return switch (answer) {
            case Answer.Text text -> Map.of("requestId", requestId, "summary", text.summary());
            case Answer.Structured structured -> Map.of("requestId", requestId, "output", structured.output());
        };
    }
}
