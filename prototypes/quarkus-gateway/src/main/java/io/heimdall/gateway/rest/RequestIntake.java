package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.Recognised;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jboss.logging.Logger;

/**
 * Receives a request of any operation: identifier, cancellation, authorisation, refusals. A resource holds one and gives
 * it the part that is its own. The log line of a request and its measure are written together, whatever its end.
 */
final class RequestIntake {

    /**
     * Request whose client may run the operation.
     *
     * @param id identifier published in the answer
     * @param recognised application the token designates, and the rank of that token
     * @param receivedAtNanos origin of the total time
     */
    record Accepted(UUID id, Recognised recognised, long receivedAtNanos) {

        Client client() {
            return recognised.client();
        }
    }

    /**
     * Part of a request that belongs to one operation.
     *
     * @param <T> what the resource method returns
     */
    @FunctionalInterface
    interface Operation<T> {
        T run(Accepted request) throws InterruptedException;
    }

    private final Logger log;
    private final RequestMetrics metrics;
    private final String operation;
    private final String details;

    /**
     * @param log category of the resource, which keeps its own lines
     * @param metrics counters of the requests that ended
     * @param operation name of the operation, first word of a line
     * @param details identifiers written after the client on every refusal, empty for none
     */
    RequestIntake(Logger log, RequestMetrics metrics, String operation, String details) {
        this.log = log;
        this.metrics = metrics;
        this.operation = operation;
        this.details = details;
    }

    /** @param authorization finds the client a token designates, or fails */
    Response receive(String header, RoutingContext routing, Function<String, Recognised> authorization, Operation<Response> operation) {
        return receive(header, routing, authorization, operation, () -> details);
    }

    /**
     * @param authorization finds the client a token designates, or fails
     * @param requestDetails identifiers of this request written after the client on a refusal, read once it is refused
     */
    Response receive(String header, RoutingContext routing, Function<String, Recognised> authorization, Operation<Response> operation,
            Supplier<String> requestDetails) {
        return receive(header, routing, authorization, operation, requestDetails, Function.identity());
    }

    /**
     * @param authorization finds the client a token designates, or fails
     * @param requestDetails identifiers of this request written after the client on a refusal, read once it is refused
     * @param refusal gives a refusal the form the resource method returns
     * @param <T> what the resource method returns
     */
    <T> T receive(String header, RoutingContext routing, Function<String, Recognised> authorization, Operation<T> operation,
            Supplier<String> requestDetails, Function<Response, T> refusal) {
        long receivedAt = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        Recognised recognised = null;
        try (Cancellation cancellation = new Cancellation(routing)) {
            recognised = authorization.apply(HttpSupport.bearer(header));
            return operation.run(new Accepted(requestId, recognised, receivedAt));
        } catch (GatewayFailure failure) {
            // A client refused at its authorisation is known all the same: the failure carries it.
            ended(failure.recognised().orElse(recognised), requestDetails.get(), failure.code().name(), "");
            return refusal.apply(FailureResponses.of(failure, requestId));
        } catch (InterruptedException e) {
            ended(recognised, requestDetails.get(), RequestMetrics.CANCELLED, "");
            return refusal.apply(Response.status(HttpSupport.CLIENT_CLOSED_REQUEST).build());
        }
    }

    /** Category of the resource. */
    Logger log() {
        return log;
    }

    /** Durations of an admitted request, as its log line writes them. */
    static String durations(Duration queued, Duration engine) {
        return "queued_ms=" + queued.toMillis() + " engine_ms=" + engine.toMillis();
    }

    /**
     * Counts a request that ended and writes its line: neither goes without the other. Called once per request.
     *
     * @param written identifiers written after the client, empty for none
     * @param outcome {@link RequestMetrics#OK}, {@link RequestMetrics#CANCELLED} or a code
     * @param figures durations and counters written after the outcome, empty for none
     */
    void ended(Recognised recognised, String written, String outcome, String figures) {
        metrics.record(recognised == null ? RequestMetrics.ANONYMOUS : recognised.client().alias(), operation, outcome);
        log.infof("%s %s%s outcome=%s%s", operation, recognised == null ? "client=" + RequestMetrics.ANONYMOUS : caller(recognised),
                spaced(written), outcome, spaced(figures));
    }

    private static String spaced(String part) {
        return part.isEmpty() ? "" : " " + part;
    }

    private static String caller(Recognised recognised) {
        return "client=" + recognised.client().alias() + " token=" + recognised.rank().name().toLowerCase(Locale.ROOT);
    }
}
