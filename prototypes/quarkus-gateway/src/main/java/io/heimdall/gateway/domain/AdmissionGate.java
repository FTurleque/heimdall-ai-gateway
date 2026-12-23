package io.heimdall.gateway.domain;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Bounds running and waiting requests. Waiting requests are served in arrival order. */
public final class AdmissionGate {

    private final int capacity;
    private final int maxActive;
    private final Semaphore slots;
    private final AtomicInteger admitted = new AtomicInteger();

    public AdmissionGate(int maxActive, int maxQueued) {
        if (maxActive < 1 || maxQueued < 0) {
            throw new IllegalArgumentException("At least one active slot and a non-negative queue are required");
        }
        this.maxActive = maxActive;
        this.capacity = maxActive + maxQueued;
        this.slots = new Semaphore(maxActive, true);
    }

    /**
     * Waits for a slot at most the given time.
     *
     * @throws GatewayFailure BUSY when the queue is full or the wait expires
     * @throws InterruptedException when the caller is cancelled; its place is released
     */
    public Permit acquire(Duration maxWait) throws InterruptedException {
        if (admitted.incrementAndGet() > capacity) {
            admitted.decrementAndGet();
            throw new GatewayFailure(GatewayFailure.Code.BUSY);
        }
        boolean acquired = false;
        try {
            acquired = slots.tryAcquire(maxWait.toNanos(), TimeUnit.NANOSECONDS);
        } finally {
            if (!acquired) {
                admitted.decrementAndGet();
            }
        }
        if (!acquired) {
            throw new GatewayFailure(GatewayFailure.Code.BUSY);
        }
        return new Permit();
    }

    public int active() {
        return maxActive - slots.availablePermits();
    }

    public int queued() {
        return Math.max(0, admitted.get() - active());
    }

    /** Occupied slot. Closing it twice has no further effect. */
    public final class Permit implements AutoCloseable {

        private final AtomicBoolean open = new AtomicBoolean(true);

        private Permit() {
        }

        @Override
        public void close() {
            if (open.compareAndSet(true, false)) {
                slots.release();
                admitted.decrementAndGet();
            }
        }
    }
}
