package io.heimdall.gateway.domain;

import java.util.Set;

/**
 * Application known to the server policy.
 *
 * @param alias bounded name used in logs
 * @param operations operations explicitly granted
 */
public record Client(String alias, Set<String> operations) {

    public Client {
        operations = Set.copyOf(operations);
    }

    public boolean mayRun(String operation) {
        return operations.contains(operation);
    }
}
