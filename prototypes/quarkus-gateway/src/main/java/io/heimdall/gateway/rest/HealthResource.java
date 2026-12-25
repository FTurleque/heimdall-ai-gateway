package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.Availability;
import io.heimdall.gateway.domain.Operations;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

/** Liveness of the process, readiness of the approved model and state of each operation. Names no application nor usage. */
@Path("/health")
public class HealthResource {

    private final Availability availability;

    public HealthResource(Availability availability) {
        this.availability = availability;
    }

    @GET
    @Path("/live")
    public Response live() {
        return Response.ok().build();
    }

    /** The status is that of the summary alone; the body tells the state of the other operations. */
    @GET
    @Path("/ready")
    @RunOnVirtualThread
    public Response ready() {
        Availability.States states = availability.states();
        Map<String, String> body = new LinkedHashMap<>();
        body.put(Operations.SUMMARY, state(states.summary()));
        body.put(Operations.VECTORS, state(states.vectors()));
        body.put(Operations.GENERATION, state(states.generation()));
        return Response.status(states.summary() ? 200 : 503).type(MediaType.APPLICATION_JSON).entity(body).build();
    }

    private static String state(boolean available) {
        return available ? "ready" : "unavailable";
    }
}
