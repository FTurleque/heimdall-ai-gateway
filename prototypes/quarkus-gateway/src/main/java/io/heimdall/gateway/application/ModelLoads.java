package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.ModelLoad;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads that requests started, each in a thread of its own: the engine abandons a load when its caller leaves, and a load
 * may outlast the request that needs it (CHM-01).
 */
final class ModelLoads implements AutoCloseable {

    /** Longest wait for the loads at shutdown: an engine that ignores the interruption cannot hold the service. */
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(2);

    private static final System.Logger LOG = System.getLogger(ModelLoads.class.getName());

    private final Duration limit;
    private final Set<Thread> running = ConcurrentHashMap.newKeySet();
    /** Keeps a load from starting beside {@link #close}, which would then never interrupt it. */
    private final Object starting = new Object();
    private boolean closed;

    /** @param limit longest load, far above the time of a request */
    ModelLoads(Duration limit) {
        this.limit = limit;
    }

    /**
     * Starts a load that nothing but {@link #close} interrupts.
     *
     * @param operation operation of the request, for the log
     * @return end of the load, completed with its failure when it fails, or at once when the service stops
     */
    CompletableFuture<Void> start(ModelLoad load, String operation) {
        CompletableFuture<Void> end = new CompletableFuture<>();
        Thread worker = Thread.ofVirtual().name("model-load").unstarted(() -> run(load, operation, end));
        synchronized (starting) {
            if (closed) {
                return CompletableFuture.failedFuture(new GatewayFailure(GatewayFailure.Code.UNAVAILABLE));
            }
            running.add(worker);
            worker.start();
        }
        return end;
    }

    private void run(ModelLoad load, String operation, CompletableFuture<Void> end) {
        long startedAtNanos = System.nanoTime();
        GatewayFailure failure = new GatewayFailure(GatewayFailure.Code.UNAVAILABLE);
        String outcome = failure.code().name();
        try {
            load.run(limit);
            failure = null;
            outcome = "LOADED";
        } catch (GatewayFailure refused) {
            failure = refused;
            outcome = refused.code().name();
        } catch (InterruptedException stopped) {
            outcome = "INTERRUPTED";
            Thread.currentThread().interrupt();
        } finally {
            running.remove(Thread.currentThread());
            LOG.log(failure == null ? Level.INFO : Level.WARNING, "model load operation={0} outcome={1} durationMs={2}", operation,
                    outcome, Long.toString(Duration.ofNanos(System.nanoTime() - startedAtNanos).toMillis()));
            if (failure == null) {
                end.complete(null);
            } else {
                end.completeExceptionally(failure);
            }
        }
    }

    /** Interrupts the loads and waits for their end, at most {@link #STOP_TIMEOUT} in all. */
    @Override
    public void close() {
        long deadline = System.nanoTime() + STOP_TIMEOUT.toNanos();
        Set<Thread> stopping;
        synchronized (starting) {
            closed = true;
            stopping = Set.copyOf(running);
        }
        stopping.forEach(Thread::interrupt);
        try {
            for (Thread worker : stopping) {
                if (!worker.join(Duration.ofNanos(deadline - System.nanoTime()))) {
                    LOG.log(Level.WARNING, "model load still running after its stop timeout");
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
