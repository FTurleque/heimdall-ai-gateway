package io.heimdall.gateway.rest;

import io.heimdall.gateway.rest.RequestCut.Reason;
import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Closes the connection of a request whose body is not whole in time. The server applies its read timeout to each wait
 * for bytes: a client that sends one byte now and then never reaches it. This deadline covers the whole body, counted
 * from the end of the headers, and stops with it: the time the engine takes is not counted.
 */
@ApplicationScoped
public class BodyDeadline {

    /** Before {@link OversizedBody}, whose dropped bodies have the same deadline. */
    private static final int PRIORITY = OversizedBody.PRIORITY + 100;

    private final long millis;

    public BodyDeadline(@ConfigProperty(name = "quarkus.http.read-timeout") Duration limit) {
        this.millis = limit.toMillis();
    }

    void register(@Observes Filters filters) {
        filters.register(this::filter, PRIORITY);
    }

    private void filter(RoutingContext context) {
        HttpServerRequest request = context.request();
        if (!request.isEnded()) {
            long timer = context.vertx().setTimer(millis, expired -> RequestCut.cut(request, Reason.BODY_TIMEOUT));
            // Completes with the body, or fails with the connection.
            request.end().onComplete(received -> context.vertx().cancelTimer(timer));
        }
        context.next();
    }
}
