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

    /** Part of a request that belongs to one operation. */
    @FunctionalInterface
    interface Operation {
        Response run(Accepted request) throws InterruptedException;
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
    Response receive(String header, RoutingContext routing, Function<String, Client> authorization, Operation operation) {
        return receive(header, routing, authorization, operation, () -> details);
    }

    /**
     * @param authorization finds the client a token designates, or fails
     * @param requestDetails identifiers of this request written after the client on a refusal, read once it is refused
     */
    Response receive(String header, RoutingContext routing, Function<String, Client> authorization, Operation operation,
            Supplier<String> requestDetails) {
        long receivedAt = System.nanoTime();
        UUID requestId = UUID.randomUUID();
        Client client = null;
        try (Cancellation cancellation = new Cancellation(routing)) {
            client = authorization.apply(HttpSupport.bearer(header));
            return operation.run(new Accepted(requestId, client, receivedAt));
        } catch (GatewayFailure failure) {
            logOutcome(client, requestDetails.get(), failure.code().name());
            return FailureResponses.of(failure.code(), requestId, failure.textIndex());
        } catch (InterruptedException e) {
            logOutcome(client, requestDetails.get(), "CANCELLED");
            return Response.status(HttpSupport.CLIENT_CLOSED_REQUEST).build();
        }
    }

    private void logOutcome(Client client, String written, String outcome) {
        log.infof("%s client=%s%s outcome=%s", name, client == null ? "unknown" : client.alias(),
                written.isEmpty() ? "" : " " + written, outcome);
    }
}
