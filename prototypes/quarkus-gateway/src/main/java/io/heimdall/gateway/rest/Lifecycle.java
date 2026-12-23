package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Builds the policy at start-up, so that an unreadable one stops the service instead of failing on the first request,
 * then loads and warms up the model in the background.
 */
@ApplicationScoped
public class Lifecycle {

    private ModelKeeper keeper;

    void start(@Observes StartupEvent ignored, ModelKeeper modelKeeper, SummarizeUseCase summaries, EmbedUseCase vectors,
            GatewayConfig config, @ConfigProperty(name = "quarkus.http.idle-timeout") Duration idleTimeout) {
        requireIdleAboveTotal(config.admission().maxTotal(), idleTimeout);
        keeper = modelKeeper;
        keeper.start();
    }

    /** The idle delay also runs while the engine computes: at or below the total time, it cuts requests still allowed to run. */
    static void requireIdleAboveTotal(Duration maxTotal, Duration idleTimeout) {
        if (maxTotal.compareTo(idleTimeout) >= 0) {
            throw new IllegalStateException("heimdall.admission.max-total (" + maxTotal
                    + ") must stay below quarkus.http.idle-timeout (" + idleTimeout + ")");
        }
    }

    void stop(@Observes ShutdownEvent ignored) {
        if (keeper != null) {
            keeper.close();
        }
    }
}
