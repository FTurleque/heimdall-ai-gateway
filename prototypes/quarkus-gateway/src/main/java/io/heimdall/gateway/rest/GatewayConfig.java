package io.heimdall.gateway.rest;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Server-side policy. Nothing here can be changed by a request. */
@ConfigMapping(prefix = "heimdall")
public interface GatewayConfig {

    Engine engine();

    Admission admission();

    /** Clients by alias. Without any client, every request is refused. */
    Map<String, Application> clients();

    /** Approved engine and model. */
    interface Engine {
        URI url();

        /** Hosts accepted besides loopback, for an isolated container network. */
        Optional<Set<String>> allowedHosts();

        String model();

        String instruction();

        String messageTemplate();

        int contextTokens();

        int outputTokens();

        int seed();

        Duration keepAlive();

        Duration loadTimeout();

        /** Time between two loads or extensions of the approved model. */
        Duration refreshPeriod();
    }

    /** Load limits. */
    interface Admission {
        int active();

        int queued();

        Duration maxWait();

        Duration maxTotal();
    }

    /** One calling application. */
    interface Application {
        String token();

        @WithDefault("none")
        Set<String> operations();
    }
}
