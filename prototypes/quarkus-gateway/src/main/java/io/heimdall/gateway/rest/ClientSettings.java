package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.TokenRank;
import io.smallrye.config.ConfigValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Reads the applications of the configuration: their tokens, their rights and their share. A refusal names its key. */
final class ClientSettings {

    private ClientSettings() {
    }

    /**
     * Refuses at start-up the reserved alias, meaningless limits, common ones included, an operation the service does not
     * offer (CFG-02) and a token blank, unresolved, declared twice (JET-03), too short (JET-05) or holding a character that is
     * not visible ASCII (JET-06).
     */
    static ClientPolicy policy(GatewayConfig config) {
        ClientLimits common = limits("heimdall.admission", config.admission().queued(), config.admission().hourlyQuota());
        List<DeclaredToken> tokens = new ArrayList<>();
        config.clients().forEach((alias, application) -> {
            if (RequestMetrics.ANONYMOUS.equals(alias)) {
                throw new IllegalStateException("heimdall.clients." + alias + ": this name stands for the requests of no application");
            }
            ClientLimits own = limits("heimdall.clients." + alias, application.queued().orElse(common.queued()),
                    application.hourlyQuota().orElse(common.hourlyQuota()));
            // The same client for both tokens: one queue and one quota.
            Client client = new Client(alias, operations("heimdall.clients." + alias + ".operations", application), own);
            String prefix = "heimdall.clients." + alias;
            tokens.add(new DeclaredToken(prefix + ".token", application.token(), client, TokenRank.CURRENT));
            ConfigValue next = application.nextToken();
            if (next.getValue() != null) {
                tokens.add(new DeclaredToken(prefix + ".next-token", next.getValue(), client, TokenRank.NEXT));
            } else if (next.getRawValue() != null) {
                // Starting without it would refuse the new token once the application switches.
                throw new IllegalStateException(prefix + ".next-token names a property that does not exist");
            }
        });
        try {
            return new ClientPolicy(tokens);
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(refused.getMessage(), refused);
        }
    }

    /** Rights of an application, none when the key is absent. A misspelt one would only show as a refusal of its requests. */
    private static Set<String> operations(String key, GatewayConfig.Application application) {
        Set<String> declared = application.operations().orElse(Set.of());
        if (declared.isEmpty() && application.declaredOperations().getRawValue() != null) {
            throw new IllegalStateException(key + " names no operation");
        }
        for (String operation : declared) {
            if (!Operations.OFFERED.contains(operation)) {
                throw new IllegalStateException(key + ": \"" + operation + "\" is not an operation of the service");
            }
        }
        return declared;
    }

    /** Names the configuration keys at fault. */
    private static ClientLimits limits(String prefix, int queued, int hourlyQuota) {
        try {
            return new ClientLimits(queued, hourlyQuota);
        } catch (IllegalArgumentException refused) {
            throw new IllegalStateException(prefix + ".queued or " + prefix + ".hourly-quota: " + refused.getMessage(), refused);
        }
    }
}
