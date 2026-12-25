package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.Recognised;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.Response;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jboss.logging.Logger;

/**
 * Receives a request of any operation: identifier, cancellation, authorisation, refusals and their log line. A resource
 * holds one and gives it the part that is its own.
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

        /** Alias and rank of the token, as every log line of the request writes them. */
        String caller() {
            return RequestIntake.caller(recognised);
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
    private final String name;
    private final String details;

    /**
     * @param log category of the resource, which keeps its own lines
     * @param name first word of a line
     * @param details identifiers written after the client on every refusal, empty for none
     */
    RequestIntake(Logger log, String name, String details) {
        this.log = log;
        this.name = name;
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
            logOutcome(failure.recognised().orElse(recognised), requestDetails.get(), failure.code().name());
            return refusal.apply(FailureResponses.of(failure.code(), requestId, failure.textIndex()));
        } catch (InterruptedException e) {
            logOutcome(recognised, requestDetails.get(), "CANCELLED");
            return refusal.apply(Response.status(HttpSupport.CLIENT_CLOSED_REQUEST).build());
        }
    }

    private void logOutcome(Recognised recognised, String written, String outcome) {
        log.infof("%s %s%s outcome=%s", name, recognised == null ? "client=unknown" : caller(recognised),
                written.isEmpty() ? "" : " " + written, outcome);
    }

    private static String caller(Recognised recognised) {
        return "client=" + recognised.client().alias() + " token=" + recognised.rank().name().toLowerCase(Locale.ROOT);
    }
}
