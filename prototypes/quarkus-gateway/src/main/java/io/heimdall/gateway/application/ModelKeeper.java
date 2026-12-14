package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.SummaryFailure;
import java.lang.System.Logger.Level;
import java.time.Duration;

/**
 * Loads the approved model before requests need it, then keeps it loaded. A request is bounded in time and cannot
 * carry a cold load: the engine abandons a load when its caller leaves.
 */
public final class ModelKeeper implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(ModelKeeper.class.getName());

    private final InferencePort inference;
    private final Duration period;
    private final Thread worker = Thread.ofVirtual().name("model-keeper").unstarted(this::run);
    private boolean failing;

    public ModelKeeper(InferencePort inference, Duration period) {
        this.inference = inference;
        this.period = period;
    }

    public void start() {
        worker.start();
    }

    private void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                refresh();
                Thread.sleep(period);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Logs changes of state only: an absent engine would otherwise repeat the same line for hours. */
    private void refresh() throws InterruptedException {
        try {
            inference.load();
            if (failing) {
                LOG.log(Level.INFO, "model loaded again");
            }
            failing = false;
        } catch (SummaryFailure failure) {
            if (!failing) {
                LOG.log(Level.WARNING, "model not loaded: {0}", failure.code());
            }
            failing = true;
        }
    }

    @Override
    public void close() {
        worker.interrupt();
    }
}
