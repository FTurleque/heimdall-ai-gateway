package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.GatewayFailure;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.Response;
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
     * @param client application the token designates
     * @param receivedAtNanos origin of the total time
     */
    record Accepted(UUID id, Client client, long receivedAtNanos) {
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
    Response receive(String header, RoutingContext routing, Function<String, Client> authorization, Operation<Response> operation) {
        return receive(header, routing, authorization, operation, () -> details);
    }

    /**
     * @param authorization finds the client a token designates, or fails
     * @param requestDetails identifiers of this request written after the client on a refusal, read once it is refused
     */
    Response receive(String header, RoutingContext routing, Function<String, Client> authorization, Operation<Response> operation,
            Supplier<String> requestDetails) {
        return receive(header, routing, authorization, operation, requestDetails, Function.identity());
    }

    /**
     * @param authorization finds the client a token designates, or fails
     * @param requestDetails identifiers of this request written after the client on a refusal, read once it is refused
     * @param refusal gives a refusal the form the resource method returns
     * @param <T> what the resource method returns
     */
    <T> T receive(String header, RoutingContext routing, Function<String, Client> authorization, Operation<T> operation,
            Supplier<String> requestDetails, Function<Response, T> refusal) {
        long receivedAt = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        Client client = null;
        try (Cancellation cancellation = new Cancellation(routing)) {
            client = authorization.apply(HttpSupport.bearer(header));
            return operation.run(new Accepted(requestId, client, receivedAt));
        } catch (GatewayFailure failure) {
            logOutcome(client, requestDetails.get(), failure.code().name());
            return refusal.apply(FailureResponses.of(failure.code(), requestId, failure.textIndex()));
        } catch (InterruptedException e) {
            logOutcome(client, requestDetails.get(), "CANCELLED");
            return refusal.apply(Response.status(HttpSupport.CLIENT_CLOSED_REQUEST).build());
        }
    }

    private void logOutcome(Client client, String written, String outcome) {
        log.infof("%s client=%s%s outcome=%s", name, client == null ? "unknown" : client.alias(),
                written.isEmpty() ? "" : " " + written, outcome);
    }
}
