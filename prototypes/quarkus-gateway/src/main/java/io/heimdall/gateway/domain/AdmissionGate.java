package io.heimdall.gateway.domain;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Bounds the running requests of the engine and the waiting requests of each application.
 *
 * <p>Each application has its own queue, served in arrival order. A freed slot goes to the waiting application served
 * the longest ago: an application waits for one request at most of each other one.
 */
public final class AdmissionGate {

    /** Queue of one application, or of the gateway itself. */
    private static final class Lane {
        private final Deque<Place> waiting = new ArrayDeque<>();
        /** Rank of its last service among all services, 0 before the first one. */
        private long lastServed;
    }

    private final int maxActive;
    /** Never held while waiting. */
    private final ReentrantLock lock = new ReentrantLock();
    /** Lanes in the order of their first request, which settles a tie between lanes never served. */
    private final List<Lane> lanes = new ArrayList<>();
    /** As many entries at most as declared applications. */
    private final Map<String, Lane> lanesByAlias = new HashMap<>();
    private final Lane ownLane = newLane();
    private int active;
    private long services;

    public AdmissionGate(int maxActive) {
        if (maxActive < 1) {
            throw new IllegalArgumentException("At least one active slot is required");
        }
        this.maxActive = maxActive;
    }

    /**
     * Takes a slot, or a place in the queue of the application. The caller must then {@linkplain Place#await wait} for
     * its turn: a place left without waiting is never freed.
     *
     * @throws GatewayFailure BUSY when the queue of the application is full, whatever the other queues hold
     */
    public Place enter(Client client) {
        lock.lock();
        try {
            return enter(lanesByAlias.computeIfAbsent(client.alias(), alias -> newLane()), client.limits().queued());
        } finally {
            lock.unlock();
        }
    }

    /**
     * Waits for a slot on behalf of the gateway itself, which has its own turn and belongs to no application.
     *
     * @throws GatewayFailure BUSY when the wait expires
     * @throws InterruptedException when the caller is cancelled; its place is released
     */
    public Permit acquire(Duration maxWait) throws InterruptedException {
        Place place;
        lock.lock();
        try {
            place = enter(ownLane, Integer.MAX_VALUE);
        } finally {
            lock.unlock();
        }
        return place.await(maxWait);
    }

    public int active() {
        lock.lock();
        try {
            return active;
        } finally {
            lock.unlock();
        }
    }

    /** Waiting requests of all queues together. */
    public int queued() {
        lock.lock();
        try {
            return lanes.stream().mapToInt(lane -> lane.waiting.size()).sum();
        } finally {
            lock.unlock();
        }
    }

    private Lane newLane() {
        Lane lane = new Lane();
        lanes.add(lane);
        return lane;
    }

    /** A free slot means that nobody waits: {@link #release} hands a slot over before it frees it. */
    private Place enter(Lane lane, int maxQueued) {
        Place place = new Place(lane);
        if (active < maxActive) {
            active++;
            serve(place);
        } else if (lane.waiting.size() < maxQueued) {
            lane.waiting.add(place);
        } else {
            throw new GatewayFailure(GatewayFailure.Code.BUSY);
        }
        return place;
    }

    private void serve(Place place) {
        services++;
        place.lane.lastServed = services;
        place.turn.countDown();
    }

    private void release() {
        lock.lock();
        try {
            Lane next = nextLane();
            if (next == null) {
                active--;
            } else {
                serve(next.waiting.remove());
            }
        } finally {
            lock.unlock();
        }
    }

    /** Waiting lane served the longest ago, or null when nobody waits. */
    private Lane nextLane() {
        Lane next = null;
        for (Lane lane : lanes) {
            if (!lane.waiting.isEmpty() && (next == null || lane.lastServed < next.lastServed)) {
                next = lane;
            }
        }
        return next;
    }

    /** Admitted request: it holds a slot, or waits for it in the queue of its application. */
    public final class Place {

        private final Lane lane;
        private final CountDownLatch turn = new CountDownLatch(1);

        private Place(Lane lane) {
            this.lane = lane;
        }

        /**
         * Waits for the slot at most the given time.
         *
         * @throws GatewayFailure BUSY when the wait expires; the place is released
         * @throws InterruptedException when the caller is cancelled; the place is released
         */
        public Permit await(Duration maxWait) throws InterruptedException {
            try {
                // The conversion saturates: a failure here would lose the slot, or leave the request in the queue.
                // A slot handed over while the wait expires is kept: it is no longer in the queue.
                if (turn.await(TimeUnit.NANOSECONDS.convert(maxWait), TimeUnit.NANOSECONDS) || !leaveQueue()) {
                    return new Permit();
                }
            } catch (InterruptedException cancelled) {
                if (!leaveQueue()) {
                    release();
                }
                throw cancelled;
            }
            throw new GatewayFailure(GatewayFailure.Code.BUSY);
        }

        /** Tells whether the request was still waiting. Otherwise it holds a slot. */
        private boolean leaveQueue() {
            lock.lock();
            try {
                return lane.waiting.remove(this);
            } finally {
                lock.unlock();
            }
        }
    }

    /** Occupied slot. Closing it twice has no further effect. */
    public final class Permit implements AutoCloseable {

        private final AtomicBoolean open = new AtomicBoolean(true);

        private Permit() {
        }

        @Override
        public void close() {
            if (open.compareAndSet(true, false)) {
                release();
            }
        }
    }
}
