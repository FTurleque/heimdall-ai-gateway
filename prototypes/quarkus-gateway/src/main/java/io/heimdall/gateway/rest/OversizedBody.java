package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.quarkus.runtime.configuration.MemorySize;
import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.util.UUID;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Gives the server's own refusal of a huge body the error of the contract: the server rejects a declared length above
 * its limit before any resource runs, with an empty answer.
 */
@ApplicationScoped
public class OversizedBody {

    /** Before the body limit of the server, registered at order -2. */
    private static final int PRIORITY = 100;

    private final long limit;

    public OversizedBody(@ConfigProperty(name = "quarkus.http.limits.max-body-size") MemorySize limit) {
        this.limit = limit.asLongValue();
    }

    void register(@Observes Filters filters) {
        filters.register(this::filter, PRIORITY);
    }

    private void filter(RoutingContext context) {
        String declared = context.request().getHeader(HttpHeaderNames.CONTENT_LENGTH);
        if (declared == null || Long.parseLong(declared) <= limit) {
            context.next();
            return;
        }
        // The body is read to its end and dropped: closing on unread bytes resets the connection, and the answer is lost.
        context.request().handler(dropped -> { }).resume();
        context.response().setStatusCode(413).putHeader(HttpHeaderNames.CONTENT_TYPE, "application/json")
                .end("{\"requestId\":\"" + UUID.randomUUID() + "\",\"code\":\"" + Code.TOO_LARGE + "\"}");
    }
}
