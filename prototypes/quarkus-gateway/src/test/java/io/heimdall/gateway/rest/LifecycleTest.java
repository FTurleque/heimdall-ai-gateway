package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Delays that contradict each other stop the service at start-up (ENT-02). */
class LifecycleTest {

    private static final Duration IDLE = Duration.ofMinutes(5);
    private static final String TOTAL = "heimdall.admission.max-total";
    private static final String IDLE_NAME = "quarkus.http.idle-timeout";

    @Test
    void acceptsATotalTimeJustBelowTheIdleDelay() {
        assertDoesNotThrow(() -> Lifecycle.requireBelow(TOTAL, IDLE.minusMillis(1), IDLE_NAME, IDLE));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    void ENT_02_S3_refusesATotalTimeThatReachesTheIdleDelay(long excess) {
        IllegalStateException refusal = assertThrows(IllegalStateException.class,
                () -> Lifecycle.requireBelow(TOTAL, IDLE.plusMillis(excess), IDLE_NAME, IDLE));
        assertTrue(refusal.getMessage().contains(TOTAL), refusal.getMessage());
        assertTrue(refusal.getMessage().contains(IDLE_NAME), refusal.getMessage());
    }
}
