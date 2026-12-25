package io.heimdall.gateway.domain;

import java.util.Set;

/**
 * Application known to the server policy.
 *
 * @param alias bounded name used in logs, distinct for each application
 * @param operations operations explicitly granted
 * @param limits share of the engine it may use
 */
public record Client(String alias, Set<String> operations, ClientLimits limits) {

    public Client {
        operations = Set.copyOf(operations);
    }

    public boolean mayRun(String operation) {
        return operations.contains(operation);
    }
}
