package io.heimdall.gateway.rest;

import io.heimdall.gateway.application.Admitter;
import io.heimdall.gateway.application.EmbedUseCase;
import io.heimdall.gateway.application.GenerateUseCase;
import io.heimdall.gateway.application.InstructionMeter;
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
    private InstructionMeter instructions;
    private Admitter admissions;

    void start(@Observes StartupEvent ignored, ModelKeeper modelKeeper, SummarizeUseCase summaries, EmbedUseCase vectors,
            GenerateUseCase generations, InstructionMeter meter, Admitter admitter,
            GatewayConfig config, @ConfigProperty(name = "quarkus.http.idle-timeout") Duration idleTimeout,
            @ConfigProperty(name = "quarkus.http.read-timeout") Duration readTimeout) {
        requirePositive("heimdall.engine.refresh-period", config.engine().refreshPeriod());
        requirePositive("heimdall.engine.load-timeout", config.engine().loadTimeout());
        requirePositive("heimdall.admission.max-wait", config.admission().maxWait());
        requireMillisecond("heimdall.admission.body-timeout", config.admission().bodyTimeout());
        // The idle delay also runs while the engine computes: it would cut requests still allowed to run.
        requireBelow("heimdall.admission.max-total", config.admission().maxTotal(), "quarkus.http.idle-timeout", idleTimeout);
        // A ceiling covers the total time of every usage: checked alone, it speaks for all of them.
        requireBelow(UsageSettings.MAX_TOTAL_CEILING, config.generation().maxTotalCeiling(), "quarkus.http.idle-timeout", idleTimeout);
        // The server closes without a log line: the deadline over the whole body must come first.
        requireBelow("heimdall.admission.body-timeout", config.admission().bodyTimeout(), "quarkus.http.read-timeout", readTimeout);
        instructions = meter;
        admissions = admitter;
        keeper = modelKeeper;
        keeper.start();
    }

    /** Stops the start of a service with a delay that could only expire at once (CFG-01). */
    static void requirePositive(String name, Duration value) {
        if (!value.isPositive()) {
            throw new IllegalStateException(name + " (" + value + ") must be above zero");
        }
    }

    /** Same for a delay the server counts in whole milliseconds: a shorter one would become zero. */
    private static void requireMillisecond(String name, Duration value) {
        if (value.toMillis() < 1) {
            throw new IllegalStateException(name + " (" + value + ") must be at least one millisecond");
        }
    }

    /** Stops the start of a service whose delays contradict each other. */
    static void requireBelow(String name, Duration value, String limitName, Duration limit) {
        if (value.compareTo(limit) >= 0) {
            throw new IllegalStateException(name + " (" + value + ") must stay below " + limitName + " (" + limit + ")");
        }
    }

    void stop(@Observes ShutdownEvent ignored) {
        if (keeper != null) {
            keeper.close();
        }
        if (instructions != null) {
            instructions.close();
        }
        if (admissions != null) {
            admissions.close();
        }
    }
}
