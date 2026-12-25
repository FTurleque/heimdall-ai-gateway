package io.heimdall.gateway.application;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.Answer;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GenerationPort;
import io.heimdall.gateway.domain.GenerationRequest;
import io.heimdall.gateway.domain.GenerationRoute;
import io.heimdall.gateway.domain.GenerationRoutes;
import io.heimdall.gateway.domain.Operations;
import java.time.Duration;

/** Authorises one generation, checks it against the route of its usage, admits it and runs it. */
public final class GenerateUseCase {

    public static final String OPERATION = Operations.GENERATION;

    /** Completed answer and the time spent waiting and in the engine. */
    public record Generation(Answer answer, Duration queued, Duration engine) {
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

    public Client authorize(String token) {
        return policy.authorize(token, OPERATION);
    }

    /** Tells whether the server declares the usage for the application: only then is its name a name of the server. */
    public boolean declares(Client client, String usage) {
        return routes.declares(client, usage);
    }

    /**
     * Runs after {@link #authorize}. The total time starts at {@code receivedAtNanos}. Every refusal that comes from
     * the request itself precedes the admission: it takes neither a slot nor a share of the quota.
     *
     * @param client application found by {@link #authorize}
     * @throws GatewayFailure INVALID_INPUT, FORBIDDEN for a usage the application does not have, CONTEXT_LIMIT,
     *         QUOTA_EXHAUSTED, BUSY, TIMEOUT, BAD_RESPONSE or UNAVAILABLE
     */
    public Generation execute(Client client, GenerationRequest request, long receivedAtNanos) throws InterruptedException {
        if (!GenerationRoutes.names(request.usage())) {
            throw new GatewayFailure(GatewayFailure.Code.INVALID_INPUT);
        }
        GenerationRoute route = routes.route(client, request.usage());
        route.accept(request);
        long waitingSince = System.nanoTime();
        try (AdmissionGate.Permit permit = admitter.admit(client, receivedAtNanos)) {
            long startedAt = System.nanoTime();
            Answer answer = port.generate(route, request, admitter.remaining(receivedAtNanos));
            return new Generation(answer, Duration.ofNanos(startedAt - waitingSince), Duration.ofNanos(System.nanoTime() - startedAt));
        }
    }
}
