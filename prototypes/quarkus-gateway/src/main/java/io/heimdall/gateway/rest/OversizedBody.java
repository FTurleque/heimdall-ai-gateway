package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.rest.RequestCut.Reason;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.quarkus.runtime.configuration.MemorySize;
import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Gives the server's own refusal of a huge body the error of the contract: the server rejects a declared length above
 * its limit before any resource runs, with an empty answer.
 */
@ApplicationScoped
public class OversizedBody {

    /** Before the body limit of the server, registered at order -2. */
    static final int PRIORITY = 100;

    /**
     * Bytes of a refused body that are read and dropped before the request is cut. A client usually reads the answer
     * once its body is sent: this leaves it the 413 up to 16 times the largest body of the contract, and bounds what a
     * larger announcement can make the server read.
     */
    static final long MAX_DROPPED_BYTES = 4L << 20;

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
        drop(context.request());
        context.response().setStatusCode(413).putHeader(HttpHeaderNames.CONTENT_TYPE, "application/json")
                .end("{\"requestId\":\"" + UUID.randomUUID() + "\",\"code\":\"" + Code.TOO_LARGE + "\"}");
    }

    /** Closing on unread bytes resets the connection and loses the answer: the body is read, up to a bound. */
    private static void drop(HttpServerRequest request) {
        AtomicBoolean cut = new AtomicBoolean();
        request.handler(dropped -> {
            if (request.bytesRead() > MAX_DROPPED_BYTES && cut.compareAndSet(false, true)) {
                RequestCut.cut(request, Reason.BODY_TOO_LARGE);
            }
        }).resume();
    }
}
