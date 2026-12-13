package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.InferencePort;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/** Liveness of the process and readiness of the approved model. */
@Path("/health")
public class HealthResource {

    private final InferencePort inference;

    public HealthResource(InferencePort inference) {
        this.inference = inference;
    }

    @GET
    @Path("/live")
    public Response live() {
        return Response.ok().build();
    }

    @GET
    @Path("/ready")
    @RunOnVirtualThread
    public Response ready() {
        return Response.status(inference.ready() ? 200 : 503).build();
    }
}
