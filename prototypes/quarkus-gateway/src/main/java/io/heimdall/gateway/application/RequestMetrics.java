package io.heimdall.gateway.application;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts the requests that ended, by application, operation and outcome, and adds up the time the admitted ones spent
 * waiting and in the engine. The counters live in memory: a restart clears them.
 *
 * <p>No key comes from a request: the callers pass aliases of the server policy or {@link #ANONYMOUS}, names of
 * operations and codes, so that the number of counters stays bounded. No lock is shared with the admission.
 */
public final class RequestMetrics {

    /** Stands for the application of a request whose token designates none, as in the log. */
    public static final String ANONYMOUS = "unknown";
    /** Outcome of a request served whole. */
    public static final String OK = "OK";
    /** Outcome of a request whose client left before its end. */
    public static final String CANCELLED = "CANCELLED";

    /** Requests of an application that ended the same way. */
    public record Measure(String client, String operation, String outcome, long count) {
    }

    /** Requests of an application admitted by its queue, whatever their outcome, and the sums of their durations. */
    public record Load(String client, String operation, long count, Duration queued, Duration engine) {
    }

    /**
     * Counters at one instant, sorted by application, operation and outcome.
     *
     * @param since instant the counters started from zero
     */
    public record Snapshot(Instant since, List<Measure> requests, List<Load> admitted) {

        public Snapshot {
            requests = List.copyOf(requests);
            admitted = List.copyOf(admitted);
        }
    }

    private record Ending(String client, String operation, String outcome) {
    }

    private record Share(String client, String operation) {
    }

    private record Totals(long count, Duration queued, Duration engine) {

        private Totals plus(Totals other) {
            return new Totals(count + other.count, queued.plus(other.queued), engine.plus(other.engine));
        }
    }

    private final Instant since;
    private final Map<Ending, Long> endings = new ConcurrentHashMap<>();
    /** One value per share: a reader never sees a count without its durations. */
    private final Map<Share, Totals> loads = new ConcurrentHashMap<>();

    /** @param since instant the service started */
    public RequestMetrics(Instant since) {
        this.since = since;
    }

    /**
     * Counts one request that ended.
     *
     * @param client alias of the application, or {@link #ANONYMOUS}
     * @param outcome {@link #OK}, {@link #CANCELLED} or the code of the refusal or failure
     */
    public void record(String client, String operation, String outcome) {
        endings.merge(new Ending(client, operation, outcome), 1L, Long::sum);
    }

    /** Adds the durations of one admitted request, whatever its outcome. */
    void recordAdmitted(String client, String operation, Duration queued, Duration engine) {
        loads.merge(new Share(client, operation), new Totals(1, queued, engine), Totals::plus);
    }

    public Snapshot snapshot() {
        List<Measure> requests = endings.entrySet().stream()
                .map(entry -> new Measure(entry.getKey().client(), entry.getKey().operation(), entry.getKey().outcome(), entry.getValue()))
                .sorted(Comparator.comparing(Measure::client).thenComparing(Measure::operation).thenComparing(Measure::outcome)).toList();
        List<Load> admitted = loads.entrySet().stream()
                .map(entry -> new Load(entry.getKey().client(), entry.getKey().operation(), entry.getValue().count(),
                        entry.getValue().queued(), entry.getValue().engine()))
                .sorted(Comparator.comparing(Load::client).thenComparing(Load::operation)).toList();
        return new Snapshot(since, requests, admitted);
    }
}
