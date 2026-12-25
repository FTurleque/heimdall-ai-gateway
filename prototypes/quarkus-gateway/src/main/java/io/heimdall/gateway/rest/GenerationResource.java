package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.ChatMessage;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.GenerationRequest;
import io.smallrye.common.annotation.Blocking;
import io.smallrye.common.annotation.RunOnVirtualThread;
import io.smallrye.mutiny.Multi;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.sse.OutboundSseEvent;
import jakarta.ws.rs.sse.Sse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.RestStreamElementType;

/**
 * HTTP side of the generation: a whole answer, or events for the client that accepts them. Logs outcomes and declared
 * usages, never instructions, texts, messages, outputs nor tokens.
 */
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

    public GenerationResource(GenerateUseCase useCase, ObjectMapper json, RequestMetrics metrics) {
        this.useCase = useCase;
        // Own copy: the reading of a request does not follow a later change of the shared mapper.
        this.json = json.copy();
        this.intake = new RequestIntake(LOG, metrics, GenerateUseCase.OPERATION, "");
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

    /**
     * Serves the client that accepts {@code text/event-stream}. A request refused, or failed before its first fragment,
     * gets the answer it would have without events; an open stream ends with one final event.
     *
     * <p>A method that returns a stream runs on the event loop unless it is declared blocking: this one waits for the
     * admission and for the first fragment.
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    @Blocking
    @RunOnVirtualThread
    public Multi<OutboundSseEvent> stream(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing,
            @Context Sse sse, byte[] body) {
        AtomicReference<String> usage = new AtomicReference<>(UNDECLARED);
        Supplier<String> details = () -> "usage=" + usage.get();
        return intake.receive(authorization, routing, useCase::authorize,
                request -> new GenerationStream(useCase, request, declared(request, body, usage), routing, sse, intake, details).open(), details,
                GenerationResource::refused);
    }

    private static Multi<OutboundSseEvent> refused(Response refusal) {
        throw new WebApplicationException(refusal);
    }

    private Response generate(RequestIntake.Accepted request, byte[] body, AtomicReference<String> usage) throws InterruptedException {
        GenerationRequest input = declared(request, body, usage);
        GenerateUseCase.Generation generation = useCase.execute(request.client(), input, request.receivedAtNanos());
        intake.ended(request.recognised(), "usage=" + usage.get(), RequestMetrics.OK,
                RequestIntake.durations(generation.queued(), generation.engine()));
        return Response.ok(result(request.id(), generation.answer()))
                .header("Server-Timing", HttpSupport.serverTiming(generation.queued(), generation.engine()))
                .build();
    }

    /** Reads the request and keeps the name of its usage for the log once the server declares it for the application. */
    private GenerationRequest declared(RequestIntake.Accepted request, byte[] body, AtomicReference<String> usage) {
        GenerationRequest input = input(body);
        if (useCase.declares(request.client(), input.usage())) {
            usage.set(input.usage());
        }
        return input;
    }

    /**
     * Accepted body: {@code usage} and, optionally, {@code text}, {@code messages}, {@code instruction} and
     * {@code responseSchema}. Any other property refuses the request, whatever it names. The route judges the content.
     */
    private GenerationRequest input(byte[] body) {
        JsonNode root = HttpSupport.jsonObject(json, body, MAX_BODY_BYTES);
        JsonNode instruction = root.get("instruction");
        JsonNode text = root.get("text");
        int expected = 1 + count(instruction) + count(text) + count(root.get("messages")) + count(root.get("responseSchema"));
        if (!root.path("usage").isTextual() || !textual(text) || !textual(instruction) || root.size() != expected) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        return new GenerationRequest(root.get("usage").textValue(), instruction == null ? null : instruction.textValue(),
                text == null ? null : text.textValue(), messages(root.get("messages")),
                HttpSupport.responseSchema(json, root.get("responseSchema"), SummaryResource.MAX_SCHEMA_BYTES));
    }

    /**
     * Reads a conversation, absent when the node is {@code null}: an array of objects that hold a {@code role} and a
     * {@code content}, and nothing else.
     *
     * @throws GatewayFailure INVALID_INPUT for any other form
     */
    private static List<ChatMessage> messages(JsonNode node) {
        if (node == null) {
            return null;
        }
        if (!node.isArray()) {
            throw new GatewayFailure(Code.INVALID_INPUT);
        }
        List<ChatMessage> messages = new ArrayList<>(node.size());
        for (JsonNode message : node) {
            if (!message.isObject() || message.size() != 2 || !message.path("role").isTextual() || !message.path("content").isTextual()) {
                throw new GatewayFailure(Code.INVALID_INPUT);
            }
            messages.add(new ChatMessage(message.get("role").textValue(), message.get("content").textValue()));
        }
        return messages;
    }

    private static int count(JsonNode property) {
        return property == null ? 0 : 1;
    }

    /** An absent property is no fault; a present one must be a string. */
    private static boolean textual(JsonNode property) {
        return property == null || property.isTextual();
    }

    private static Map<String, Object> result(UUID requestId, Answer answer) {
        return switch (answer) {
            case Answer.Text text -> Map.of("requestId", requestId, "text", text.summary());
            case Answer.Structured structured -> Map.of("requestId", requestId, "output", structured.output());
        };
    }
}
