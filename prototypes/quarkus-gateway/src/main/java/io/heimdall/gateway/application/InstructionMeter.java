package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.InstructionCounts;
import io.heimdall.gateway.domain.InstructionProbe;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.PromptStrategy;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Has the engine count the instruction of a profile once, then keeps the count until the service stops (PRS-08). A
 * runtime that is not the qualified one is refused before any use of the count: it never expires.
 *
 * <p>One measure runs at a time, in the active slot and outside any quota, so that the engine never runs it beside the
 * inference of a request.
 */
public final class InstructionMeter implements InstructionCounts, AutoCloseable {

    private static final System.Logger LOG = System.getLogger(InstructionMeter.class.getName());

    private final InstructionProbe probe;
    private final AdmissionGate gate;
    private final Duration timeout;
    private final Map<ModelProfile, Integer> counts = new ConcurrentHashMap<>();
    /** Last failure of each profile without a count. */
    private final Map<ModelProfile, GatewayFailure.Code> failures = new ConcurrentHashMap<>();
    /** Thread of the measure in progress, or null. */
    private final AtomicReference<Thread> measuring = new AtomicReference<>();
    private volatile boolean closed;

    /** @param timeout longest wait for the active slot, then longest measure, which may load the model */
    public InstructionMeter(InstructionProbe probe, AdmissionGate gate, Duration timeout) {
        this.probe = probe;
        this.gate = gate;
        this.timeout = timeout;
    }

    @Override
    public OptionalInt tokens(ModelProfile profile) {
        Integer count = counts.get(profile);
        return count == null ? OptionalInt.empty() : OptionalInt.of(count);
    }

    /** The caller may hold the active slot: the measure waits for it in a thread of its own. */
    @Override
    public void request(ModelProfile profile) {
        Thread worker = Thread.ofVirtual().name("instruction-meter").unstarted(() -> {
            try {
                countOnce(profile);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            } finally {
                measuring.set(null);
            }
        });
        if (measuring.compareAndSet(null, worker)) {
            worker.start();
        }
    }

    /**
     * Counts the instruction of a profile in the calling thread, which must not hold the active slot. A failure is logged
     * and leaves no count. Does nothing for a model without its own instruction, nor while another measure runs.
     */
    public void measure(ModelProfile profile) throws InterruptedException {
        if (profile.strategy() != PromptStrategy.EMBEDDED || !measuring.compareAndSet(null, Thread.currentThread())) {
            return;
        }
        try {
            countOnce(profile);
        } finally {
            measuring.set(null);
        }
    }

    private void countOnce(ModelProfile profile) throws InterruptedException {
        // A request can read the absence of a count just before the previous measure ends.
        if (closed || counts.containsKey(profile)) {
            return;
        }
        try (AdmissionGate.Permit permit = gate.acquire(timeout)) {
            int tokens = probe.count(profile, timeout);
            counts.put(profile, tokens);
            // As text: a number would take the separators of the locale.
            LOG.log(Level.INFO, "profile instruction counted: profile={0} version={1} tokens={2}", profile.id(), profile.version(),
                    String.valueOf(tokens));
        } catch (GatewayFailure failure) {
            // Changes of cause only: each request that needs the count asks for it again.
            if (failures.put(profile, failure.code()) != failure.code()) {
                LOG.log(Level.WARNING, "profile instruction not counted: profile={0} version={1} cause={2}", profile.id(),
                        profile.version(), failure.code());
            }
        }
    }

    /** Interrupts the measure in progress and starts no other. */
    @Override
    public void close() {
        closed = true;
        Thread worker = measuring.get();
        if (worker != null) {
            worker.interrupt();
        }
    }
}
