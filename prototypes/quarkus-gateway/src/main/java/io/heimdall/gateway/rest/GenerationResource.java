package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRequest;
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
import java.util.concurrent.atomic.AtomicReference;
import org.jboss.logging.Logger;

/** HTTP side of the generation. Logs outcomes and declared usages, never instructions, texts, outputs nor tokens. */
@Path("/v1/generations")
public class GenerationResource {

    /** Bound the contract publishes for the body. */
    static final int MAX_BODY_BYTES = 65_536;

    /** Written in place of a usage the server does not declare for the application: such a name comes from the client. */
    private static final String UNDECLARED = "-";

    private static final Logger LOG = Logger.getLogger(GenerationResource.class);

    private final GenerateUseCase useCase;
    private final ObjectMapper json;
    private final RequestIntake intake;

    public GenerationResource(GenerateUseCase useCase, ObjectMapper json) {
        this.useCase = useCase;
        // Own copy: the reading of a request does not follow a later change of the shared mapper.
        this.json = json.copy();
        this.intake = new RequestIntake(LOG, "generation", "");
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @RunOnVirtualThread
    public Response generate(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing, byte[] body) {
        AtomicReference<String> usage = new AtomicReference<>(UNDECLARED);
        return intake.receive(authorization, routing, useCase::authorize, request -> generate(request, body, usage),
                () -> "usage=" + usage.get());
    }

    private Response generate(RequestIntake.Accepted request, byte[] body, AtomicReference<String> usage) throws InterruptedException {
        GenerationRequest input = input(body);
        if (useCase.declares(request.client(), input.usage())) {
            usage.set(input.usage());
        }
        GenerateUseCase.Generation generation = useCase.execute(request.client(), input, request.receivedAtNanos());
        LOG.infof("generation client=%s usage=%s outcome=OK queued_ms=%d engine_ms=%d", request.client().alias(), usage.get(),
                generation.queued().toMillis(), generation.engine().toMillis());
        return Response.ok(result(request.id(), generation.answer()))
                .header("Server-Timing", HttpSupport.serverTiming(generation.queued(), generation.engine()))
                .build();
    }

    /**
     * Accepted body: {@code usage}, {@code text} and, optionally, {@code instruction} and {@code responseSchema}. Any
     * other property refuses the request, whatever it names.
     */
    private GenerationRequest input(byte[] body) {
        JsonNode root = HttpSupport.jsonObject(json, body, MAX_BODY_BYTES);
        JsonNode instruction = root.get("instruction");
        int expected = 2 + (instruction == null ? 0 : 1) + (root.has("responseSchema") ? 1 : 0);
        if (!root.path("usage").isTextual() || !root.path("text").isTextual() || instruction != null && !instruction.isTextual()
                || root.size() != expected) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        return new GenerationRequest(root.get("usage").textValue(), instruction == null ? null : instruction.textValue(),
                root.get("text").textValue(),
                HttpSupport.responseSchema(json, root.get("responseSchema"), SummaryResource.MAX_SCHEMA_BYTES));
    }

    private static Map<String, Object> result(UUID requestId, Answer answer) {
        return switch (answer) {
            case Answer.Text text -> Map.of("requestId", requestId, "text", text.summary());
            case Answer.Structured structured -> Map.of("requestId", requestId, "output", structured.output());
        };
    }
}
