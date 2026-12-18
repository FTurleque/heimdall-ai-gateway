package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.ModelKeeper;
import io.heimdall.gateway.application.SummarizeUseCase;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * Builds the policy at start-up, so that an unreadable one stops the service instead of failing on the first request,
 * then loads and warms up the model in the background.
 */
@ApplicationScoped
public class Lifecycle {

    private ModelKeeper keeper;

    void start(@Observes StartupEvent ignored, ModelKeeper modelKeeper, SummarizeUseCase summaries, EmbedUseCase vectors) {
        keeper = modelKeeper;
        keeper.start();
    }

    void stop(@Observes ShutdownEvent ignored) {
        if (keeper != null) {
            keeper.close();
        }
    }
}
