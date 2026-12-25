package io.heimdall.gateway.domain;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/**
 * Counts the requests admitted per application and per hour. The hour of an application opens with its first admitted
 * request. The counters live in memory: a restart clears them.
 */
public final class ClientQuota {

    private static final long PERIOD_NANOS = Duration.ofHours(1).toNanos();

    private static final class Period {
        private final long openedAtNanos;
        private int admitted;

        private Period(long openedAtNanos) {
            this.openedAtNanos = openedAtNanos;
        }
    }

    /** One request counted in the hour that was open when it was reserved. */
    public final class Reservation {

        private final String alias;
        private final Period period;

        private Reservation(String alias, Period period) {
            this.alias = alias;
            this.period = period;
        }

        /** Takes the request off the count, once: it was refused for lack of a place. */
        public void giveBack() {
            lock.lock();
            try {
                period.admitted--;
                if (period.admitted == 0) {
                    // No request was admitted: the hour is not open.
                    periods.remove(alias, period);
                }
            } finally {
                lock.unlock();
            }
        }
    }

    private final ReentrantLock lock = new ReentrantLock();
    private final LongSupplier nanoTime;
    /** Open hours by alias: as many entries at most as declared applications. */
    private final Map<String, Period> periods = new HashMap<>();

    /** @param nanoTime monotonic clock, such as {@link System#nanoTime()} */
    public ClientQuota(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /**
     * Counts one more request of the application.
     *
     * @throws GatewayFailure QUOTA_EXHAUSTED when the application has used its quota of the hour
     */
    public Reservation reserve(Client client) {
        lock.lock();
        try {
            Period period = openPeriod(client.alias());
            if (period.admitted >= client.limits().hourlyQuota()) {
                throw new GatewayFailure(GatewayFailure.Code.QUOTA_EXHAUSTED);
            }
            period.admitted++;
            return new Reservation(client.alias(), period);
        } finally {
            lock.unlock();
        }
    }

    private Period openPeriod(String alias) {
        long now = nanoTime.getAsLong();
        Period period = periods.get(alias);
        if (period == null || now - period.openedAtNanos >= PERIOD_NANOS) {
            period = new Period(now);
            periods.put(alias, period);
        }
        return period;
    }
}
