package io.heimdall.gateway.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Usages each application may name, and the route the server chose for each of them. An empty set serves nobody. */
public final class GenerationRoutes {

    /** Bound the contract sets on the name of a usage. */
    public static final int MAX_USAGE_LENGTH = 64;

    /** Form the contract sets on the name of a usage: lower-case letters and digits, joined by single hyphens. */
    private static final Pattern USAGE = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private final Map<String, Map<String, GenerationRoute>> routesByAlias = new HashMap<>();

    /**
     * @param routesByAlias routes of each application, by usage
     * @throws IllegalArgumentException for a usage whose name the contract refuses
     */
    public GenerationRoutes(Map<String, Map<String, GenerationRoute>> routesByAlias) {
        routesByAlias.forEach((alias, routes) -> {
            for (String usage : routes.keySet()) {
                if (!names(usage)) {
                    throw new IllegalArgumentException("Usage of client " + alias + " outside the form of the contract");
                }
            }
            this.routesByAlias.put(alias, Map.copyOf(routes));
        });
    }

    /** Tells whether the text has the form of a usage name. */
    public static boolean names(String usage) {
        return usage != null && usage.length() <= MAX_USAGE_LENGTH && USAGE.matcher(usage).matches();
    }

    /** Tells whether the server declares a usage for any application. */
    public boolean declaresAny() {
        return routesByAlias.values().stream().anyMatch(routes -> !routes.isEmpty());
    }

    /** Tells whether the server declares the usage for the application. */
    public boolean declares(Client client, String usage) {
        return usage != null && routesByAlias.getOrDefault(client.alias(), Map.of()).containsKey(usage);
    }

    /**
     * Route of a usage of the application. The refusal is the same whether another application declares the usage or
     * none does.
     *
     * @throws GatewayFailure FORBIDDEN for a usage the server does not declare for the application
     */
    public GenerationRoute route(Client client, String usage) {
        if (!declares(client, usage)) {
            throw new GatewayFailure(GatewayFailure.Code.FORBIDDEN);
        }
        return routesByAlias.get(client.alias()).get(usage);
    }
}
