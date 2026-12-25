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
        // The end handlers never run for a client that left before they were added.
        if (routing.response().closed()) {
            interrupt();
        }
    }

    /**
     * Interrupts a thread that outlives the request thread when the client leaves, for as long as the request lasts.
     * Interrupting it once it ended has no effect.
     */
    static void watch(RoutingContext routing, Thread worker) {
        routing.addEndHandler(end -> {
            if (end.failed()) {
                worker.interrupt();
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
