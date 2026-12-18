package io.heimdall.gateway.rest;

import io.vertx.ext.web.RoutingContext;

/** Interrupts the request thread when the client leaves, until the request is closed. */
final class Cancellation implements AutoCloseable {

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
