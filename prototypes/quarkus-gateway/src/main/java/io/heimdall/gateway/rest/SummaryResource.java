package io.heimdall.gateway.rest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.OutputSchema;
import io.heimdall.gateway.domain.SummaryFailure;
import io.heimdall.gateway.domain.SummaryFailure.Code;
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
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jboss.logging.Logger;

/** HTTP side of the proposed contract. Logs outcomes, never contents nor tokens. */
@Path("/v1/summaries")
public class SummaryResource {

    private static final Logger LOG = Logger.getLogger(SummaryResource.class);
    private static final int MAX_BODY_BYTES = 65_536;
    private static final int MAX_SCHEMA_BYTES = 4_096;
    private static final int CLIENT_CLOSED_REQUEST = 499;
    private static final String BEARER = "Bearer ";

    private record Input(String text, OutputSchema schema) {
    }

    private final SummarizeUseCase useCase;
    private final ObjectMapper json;
    /** Model, version and prompt strategy of every request (PRS-05); identifiers only, never an instruction. */
    private final String model;

    public SummaryResource(SummarizeUseCase useCase, ObjectMapper json, ModelProfile profile) {
        this.useCase = useCase;
        this.json = json;
        this.model = "profile=" + profile.id() + " version=" + profile.version() + " strategy=" + profile.strategy();
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @RunOnVirtualThread
    public Response summarize(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing, byte[] body) {
        long receivedAt = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        Client client = null;
        try (Cancellation cancellation = new Cancellation(routing)) {
            client = useCase.authorize(bearer(authorization));
            Input input = input(body);
            SummarizeUseCase.Summary summary = useCase.execute(input.text(), input.schema(), receivedAt);
            LOG.infof("summary client=%s %s outcome=OK queued_ms=%d engine_ms=%d", client.alias(), model,
                    summary.queued().toMillis(), summary.engine().toMillis());
            return Response.ok(result(requestId, summary.answer()))
                    .header("Server-Timing", "queue;dur=" + millis(summary.queued()) + ", engine;dur=" + millis(summary.engine()))
                    .build();
        } catch (SummaryFailure failure) {
            LOG.infof("summary client=%s %s outcome=%s", client == null ? "unknown" : client.alias(), model, failure.code());
            return FailureResponses.of(failure.code(), requestId);
        } catch (InterruptedException e) {
            LOG.infof("summary client=%s %s outcome=CANCELLED", client == null ? "unknown" : client.alias(), model);
            return Response.status(CLIENT_CLOSED_REQUEST).build();
        }
    }

    /** Accepted body: {@code text} and, optionally, {@code responseSchema}. Any other property refuses the request. */
    private Input input(byte[] body) {
        if (body.length > MAX_BODY_BYTES) {
            throw new SummaryFailure(Code.TOO_LARGE);
        }
        try {
            JsonNode root = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
            if (root != null && root.isObject() && root.path("text").isTextual()
                    && root.size() == (root.has("responseSchema") ? 2 : 1)) {
                return new Input(root.get("text").textValue(), schema(root.get("responseSchema")));
            }
        } catch (IOException e) {
            LOG.debug("Unreadable JSON body");
        }
        throw new SummaryFailure(Code.INVALID_INPUT);
    }

    private OutputSchema schema(JsonNode node) throws JsonProcessingException {
        if (node == null) {
            return null;
        }
        if (!node.isObject() || json.writeValueAsBytes(node).length > MAX_SCHEMA_BYTES) {
            throw new SummaryFailure(Code.INVALID_INPUT);
        }
        return OutputSchema.of(json.convertValue(node, Map.class));
    }

    private static Map<String, Object> result(UUID requestId, Answer answer) {
        return switch (answer) {
            case Answer.Text text -> Map.of("requestId", requestId, "summary", text.summary());
            case Answer.Structured structured -> Map.of("requestId", requestId, "output", structured.output());
        };
    }

    private static String bearer(String authorization) {
        return authorization != null && authorization.startsWith(BEARER) ? authorization.substring(BEARER.length()) : null;
    }

    private static String millis(Duration duration) {
        return String.format(Locale.ROOT, "%.3f", duration.toNanos() / 1_000_000.0);
    }

    /** Interrupts the request thread when the client leaves, until the request is closed. */
    private static final class Cancellation implements AutoCloseable {

        private final Thread worker = Thread.currentThread();
        private boolean open = true;

        Cancellation(RoutingContext routing) {
            routing.addEndHandler(end -> {
                if (end.failed()) {
                    interrupt();
                }
            });
        }

        private synchronized void interrupt() {
            if (open) {
                worker.interrupt();
            }
        }

        @Override
        public synchronized void close() {
            open = false;
        }
    }
}
