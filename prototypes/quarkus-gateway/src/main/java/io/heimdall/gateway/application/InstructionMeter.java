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
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/**
 * Has the engine count the instruction of a profile once, then keeps the count until the service stops (PRS-08). A
 * runtime that is not the qualified one is refused before any use of the count: it never expires.
 *
 * <p>One measure runs at a time, in the active slot and outside any quota, so that the engine never runs it beside the
 * inference of a request. A profile whose measure failed waits for a while before the next one: the slot stays with the
 * requests meanwhile (PRS-09).
 */
public final class InstructionMeter implements InstructionCounts, AutoCloseable {

    /** Failed measure, a wait for the slot that expired included. */
    private record Failure(GatewayFailure.Code code, long atNanos) {
    }

    private static final System.Logger LOG = System.getLogger(InstructionMeter.class.getName());

    private final InstructionProbe probe;
    private final AdmissionGate gate;
    private final Duration timeout;
    private final Duration retryDelay;
    private final LongSupplier nanoTime;
    private final Map<ModelProfile, Integer> counts = new ConcurrentHashMap<>();
    /** Last failure of each profile without a count. */
    private final Map<ModelProfile, Failure> failures = new ConcurrentHashMap<>();
    /** Thread of the measure in progress, or null. */
    private final AtomicReference<Thread> measuring = new AtomicReference<>();
    private volatile boolean closed;

    /**
     * @param timeout longest wait for the active slot, then longest measure, which may load the model
     * @param retryDelay time without a measure of a profile after the end of a failed one
     * @param nanoTime monotonic clock, such as {@link System#nanoTime()}
     */
    public InstructionMeter(InstructionProbe probe, AdmissionGate gate, Duration timeout, Duration retryDelay, LongSupplier nanoTime) {
        this.probe = probe;
        this.gate = gate;
        this.timeout = timeout;
        this.retryDelay = retryDelay;
        this.nanoTime = nanoTime;
    }

    @Override
    public OptionalInt tokens(ModelProfile profile) {
        Integer count = counts.get(profile);
        return count == null ? OptionalInt.empty() : OptionalInt.of(count);
    }

    /** The caller may hold the active slot: the measure waits for it in a thread of its own. */
    @Override
    public void request(ModelProfile profile) {
        if (failedRecently(profile)) {
            // Before the thread below, which would take the place of the measure of another profile.
            return;
        }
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
     * Waits for the measure in progress. The caller must not hold the active slot.
     *
     * @return whether this measure gave the count of the profile; false for a profile already counted
     */
    public boolean awaitCount(ModelProfile profile) throws InterruptedException {
        Thread worker = measuring.get();
        if (profile.runtime().strategy() != PromptStrategy.EMBEDDED || worker == null || counts.containsKey(profile)) {
            return false;
        }
        worker.join();
        return counts.containsKey(profile);
    }

    private void countOnce(ModelProfile profile) throws InterruptedException {
        // The previous measure can end just after a request looked at its result.
        if (closed || counts.containsKey(profile) || failedRecently(profile)) {
            return;
        }
        try (AdmissionGate.Permit permit = gate.acquire(timeout)) {
            int tokens = probe.count(profile, timeout);
            counts.put(profile, tokens);
            // As text: a number would take the separators of the locale.
            LOG.log(Level.INFO, "profile instruction counted: profile={0} version={1} tokens={2}", profile.id(), profile.version(),
                    String.valueOf(tokens));
        } catch (GatewayFailure failure) {
            Failure previous = failures.put(profile, new Failure(failure.code(), nanoTime.getAsLong()));
            // Changes of cause only: a request that needs the count asks for it again after each delay.
            if (previous == null || previous.code() != failure.code()) {
                LOG.log(Level.WARNING, "profile instruction not counted: profile={0} version={1} cause={2}", profile.id(),
                        profile.version(), failure.code());
            }
        }
    }

    private boolean failedRecently(ModelProfile profile) {
        Failure last = failures.get(profile);
        return last != null && nanoTime.getAsLong() - last.atNanos() < TimeUnit.NANOSECONDS.convert(retryDelay);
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
