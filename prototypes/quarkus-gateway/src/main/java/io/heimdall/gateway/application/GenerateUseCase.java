package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.FragmentSink;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.Recognised;
import io.heimdall.gateway.domain.StreamEnd;
import java.time.Duration;
import java.util.Optional;

/**
 * Authorises one generation, checks it against the route of its usage, admits it and runs it, as a whole answer or piece
 * by piece. Nothing of a request outlives it.
 */
public final class GenerateUseCase {

    public static final String OPERATION = Operations.GENERATION;

    /** Completed answer and the time spent waiting and in the engine. */
    public record Generation(Answer answer, Duration queued, Duration engine) {
    }

    /** Time a complete streamed output spent waiting and in the engine. */
    public record Streamed(Duration queued, Duration engine) {
    }

    private final ClientPolicy policy;
    private final GenerationRoutes routes;
    private final Admitter admitter;
    private final GenerationPort port;

    public GenerateUseCase(ClientPolicy policy, GenerationRoutes routes, Admitter admitter, GenerationPort port) {
        this.policy = policy;
        this.routes = routes;
        this.admitter = admitter;
        this.port = port;
    }

    public Recognised authorize(String token) {
        return policy.authorize(token, OPERATION);
    }

    /** Tells whether the server declares the usage for the application: only then is its name a name of the server. */
    public boolean declares(Client client, String usage) {
        return routes.declares(client, usage);
    }

    /** Published profile that serves a usage of the application; empty for a base model and for an undeclared usage. */
    public Optional<ModelProfile> profile(Client client, String usage) {
        return declares(client, usage) ? routes.route(client, usage).profile() : Optional.empty();
    }

    /**
     * Runs after {@link #authorize}. The total time is the one of the route and starts at
     * {@code receivedAtNanos}. Every refusal that comes from
     * the request itself precedes the admission: it takes neither a slot nor a share of the quota.
     *
     * @param client application found by {@link #authorize}
     * @throws GatewayFailure INVALID_INPUT, FORBIDDEN for a usage the application does not have, CONTEXT_LIMIT,
     *         QUOTA_EXHAUSTED, BUSY, TIMEOUT, BAD_RESPONSE or UNAVAILABLE
     */
    public Generation execute(Client client, GenerationRequest request, long receivedAtNanos) throws InterruptedException {
        GenerationRoute route = routeOf(client, request);
        route.accept(request);
        try (Admission admission = admitter.admit(client, OPERATION, receivedAtNanos, route.maxTotal())) {
            Answer answer = port.generate(route, request, admission.remaining(), admission::await);
            return new Generation(answer, admission.queued(), admission.engine());
        }
    }

    /**
     * Runs after {@link #authorize} and pushes the output to the sink as the engine produces it. The refusals and the
     * total time are those of {@link #execute}; the slot is held until the output ends, whatever its end.
     *
     * @param client application found by {@link #authorize}
     * @param sink receiver of the pieces, called on the thread of the caller
     * @throws GatewayFailure before any piece: INVALID_INPUT, also for a request with a schema, FORBIDDEN, CONTEXT_LIMIT,
     *         QUOTA_EXHAUSTED or BUSY; before or after pieces: TIMEOUT, UNAVAILABLE, or BAD_RESPONSE, also for an output
     *         cut at the token bound of the route
     * @throws InterruptedException when the caller is cancelled; the slot is given back
     */
    public Streamed stream(Client client, GenerationRequest request, long receivedAtNanos, FragmentSink sink)
            throws InterruptedException {
        GenerationRoute route = routeOf(client, request);
        if (request.schema() != null) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        route.accept(request);
        try (Admission admission = admitter.admit(client, OPERATION, receivedAtNanos, route.maxTotal())) {
            if (port.stream(route, request, admission.remaining(), admission::await, sink) == StreamEnd.TRUNCATED) {
                throw new GatewayFailure(GatewayFailure.Code.BAD_RESPONSE);
            }
            return new Streamed(admission.queued(), admission.engine());
        }
    }

    /** @throws GatewayFailure INVALID_INPUT for a name outside the form of the contract, FORBIDDEN for an undeclared usage */
    private GenerationRoute routeOf(Client client, GenerationRequest request) {
        if (!GenerationRoutes.names(request.usage())) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        return routes.route(client, request.usage());
    }
}
