package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InferencePort;
import io.heimdall.gateway.domain.ModelLoad;
import java.lang.System.Logger.Level;
import java.time.Duration;

/**
 * Loads the approved model before requests need it, then extends its stay in memory. A model that a request of another one
 * evicted comes back with the next summary only.
 *
 * <p>The first inference of an engine can outlast a request even with its model loaded, because the engine prepares
 * its computation then. The service therefore declares itself ready after one inference on a fixed text.
 */
public final class ModelKeeper implements AutoCloseable {

    /** Waits for what a refused warm-up asked for, such as the count of an instruction. */
    @FunctionalInterface
    public interface Recovery {

        /**
         * Tells whether the warm-up can now succeed. Called without the active slot.
         *
         * @throws InterruptedException when the service stops
         */
        boolean obtained() throws InterruptedException;
    }

    /** Synthetic text of the warm-up inference. No client content is involved. */
    public static final String WARM_UP_TEXT = "Texte d'essai interne de la passerelle. La médiathèque fictive de "
            + "Valbrume ouvre une salle d'étude au printemps. Elle propose vingt places et un accès gratuit. "
            + "Les inscriptions commencent un mois avant l'ouverture.";

    /** Longest wait for the worker at shutdown: an engine that ignores the interruption cannot hold the service. */
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(2);

    /** Longest call of an extension: a silent engine must not keep the slot from the requests. */
    private static final Duration EXTENSION_TIMEOUT = Duration.ofSeconds(2);

    private static final System.Logger LOG = System.getLogger(ModelKeeper.class.getName());

    private final InferencePort inference;
    private final AdmissionGate gate;
    private final Duration period;
    private final Duration warmUpTimeout;
    private final Recovery recovery;
    private final Thread worker = Thread.ofVirtual().name("model-keeper").unstarted(this::run);
    private volatile boolean warm;
    private boolean failing;

    public ModelKeeper(InferencePort inference, AdmissionGate gate, Duration period, Duration warmUpTimeout, Recovery recovery) {
        this.inference = inference;
        this.gate = gate;
        this.period = period;
        this.warmUpTimeout = warmUpTimeout;
        this.recovery = recovery;
    }

    public void start() {
        worker.start();
    }

    /** Tells whether the warm-up inference succeeded and the engine still holds the approved runtime, in memory or not. */
    public boolean ready(Duration remaining) {
        return warm && inference.ready(remaining);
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
            if (warm) {
                extend();
            } else {
                warmUpOrRecover();
            }
            if (failing) {
                LOG.log(Level.INFO, "model kept again");
            }
            failing = false;
        } catch (GatewayFailure failure) {
            if (!failing) {
                LOG.log(Level.WARNING, warm ? "model not kept: {0}" : "model not warmed up: {0}", failure.code());
            }
            failing = true;
        }
    }

    /**
     * Extends the time the model stays in memory, unless a request runs or the engine evicted it: loading it again would
     * evict the model of another request (CHM-03). The slot keeps a request from evicting it meanwhile.
     */
    private void extend() throws InterruptedException {
        try (AdmissionGate.Permit permit = freeSlot()) {
            if (permit != null && inMemory()) {
                inference.modelLoad().run(EXTENSION_TIMEOUT);
            }
        }
    }

    /** The slot when nobody holds it, or null: a request that runs keeps its model in memory by itself. */
    private AdmissionGate.Permit freeSlot() throws InterruptedException {
        try {
            return gate.acquire(Duration.ZERO);
        } catch (GatewayFailure busy) {
            return null;
        }
    }

    /** An engine out of reach has stopped: it prepares its computation again, so the warm-up is due again. */
    private boolean inMemory() throws InterruptedException {
        try {
            return inference.modelLoad().done(EXTENSION_TIMEOUT);
        } catch (GatewayFailure failure) {
            if (failure.code() == GatewayFailure.Code.UNAVAILABLE) {
                warm = false;
            }
            throw failure;
        }
    }

    /** Tries again at once only when the recovery removed the cause: any other failure waits for the next period. */
    private void warmUpOrRecover() throws InterruptedException {
        try {
            warmUp(inference.modelLoad());
        } catch (GatewayFailure refusal) {
            if (!recovery.obtained()) {
                throw refusal;
            }
            warmUp(null);
        }
    }

    /**
     * Takes the active slot, outside any quota, so that the engine never runs this load and this inference beside the ones
     * of a request.
     *
     * @param load load that precedes the inference, or null when it has just been done
     */
    private void warmUp(ModelLoad load) throws InterruptedException {
        try (AdmissionGate.Permit permit = gate.acquire(warmUpTimeout)) {
            if (load != null) {
                load.run(warmUpTimeout);
            }
            inference.summarize(WARM_UP_TEXT, null, warmUpTimeout, needed -> { });
        }
        warm = true;
        LOG.log(Level.INFO, "model warmed up");
    }

    /** Stops the worker and waits for its end, at most {@link #STOP_TIMEOUT}. */
    @Override
    public void close() {
        worker.interrupt();
        if (worker.getState() == Thread.State.NEW) {
            return;
        }
        try {
            if (!worker.join(STOP_TIMEOUT)) {
                LOG.log(Level.WARNING, "model keeper still running after its stop timeout");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
