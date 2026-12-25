package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.Operations;
import io.smallrye.common.annotation.RunOnVirtualThread;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jboss.logging.Logger;

/**
 * Usage counters of every application, for the client that holds the right to read them. The reading takes neither a slot
 * nor a share of a quota, and does not ask the engine.
 */
@Path("/v1/metrics")
public class MetricsResource {

    private static final Logger LOG = Logger.getLogger(MetricsResource.class);

    private final ClientPolicy clients;
    private final RequestMetrics metrics;
    private final RequestIntake intake;

    public MetricsResource(ClientPolicy clients, RequestMetrics metrics) {
        this.clients = clients;
        this.metrics = metrics;
        this.intake = new RequestIntake(LOG, metrics, Operations.METRICS, "");
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @RunOnVirtualThread
    public Response read(@HeaderParam("Authorization") String authorization, @Context RoutingContext routing) {
        return intake.receive(authorization, routing, token -> clients.authorize(token, Operations.METRICS), this::read);
    }

    /** The reading in progress is counted once its counters are copied: the next one shows it. */
    private Response read(RequestIntake.Accepted request) {
        Map<String, Object> body = body(metrics.snapshot());
        intake.ended(request.recognised(), "", RequestMetrics.OK, "");
        return Response.ok(body).build();
    }

    private static Map<String, Object> body(RequestMetrics.Snapshot snapshot) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("since", snapshot.since().toString());
        body.put("requests", snapshot.requests());
        body.put("admitted", snapshot.admitted().stream().map(MetricsResource::load).toList());
        return body;
    }

    private static Map<String, Object> load(RequestMetrics.Load load) {
        Map<String, Object> published = new LinkedHashMap<>();
        published.put("client", load.client());
        published.put("operation", load.operation());
        published.put("count", load.count());
        published.put("queuedMs", load.queued().toMillis());
        published.put("engineMs", load.engine().toMillis());
        return published;
    }
}
