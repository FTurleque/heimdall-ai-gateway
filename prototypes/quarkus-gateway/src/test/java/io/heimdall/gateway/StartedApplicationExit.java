package io.heimdall.gateway;

import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.interceptor.Interceptor;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Ends an application that started, when a start-up test asks for it: the test then reads exit code 0 instead of
 * waiting for a service that never stops.
 */
@ApplicationScoped
public class StartedApplicationExit {

    static final String PROPERTY = "test.exit-once-started";

    void started(@Observes @Priority(Interceptor.Priority.LIBRARY_AFTER) StartupEvent ignored,
            @ConfigProperty(name = PROPERTY, defaultValue = "false") boolean exit) {
        if (exit) {
            Quarkus.asyncExit(0);
        }
    }
}
