package io.heimdall.gateway.rest;

import io.vertx.core.http.HttpServerRequest;
import org.jboss.logging.Logger;

/**
 * Closes the connection of a request that goes over a bound, and logs it without anything the client sent.
 *
 * <p>On HTTP/2 the other requests of the connection end with it. Resetting the stream alone would leave the server
 * waiting for its body, until its read timeout closes the connection all the same.
 */
final class RequestCut {

    private static final Logger LOG = Logger.getLogger(RequestCut.class);

    /** Bound that was exceeded. */
    enum Reason {
        BODY_TIMEOUT, BODY_TOO_LARGE
    }

    private RequestCut() {
    }

    static void cut(HttpServerRequest request, Reason reason) {
        LOG.infof("connection closed reason=%s", reason);
        request.connection().close();
    }
}
