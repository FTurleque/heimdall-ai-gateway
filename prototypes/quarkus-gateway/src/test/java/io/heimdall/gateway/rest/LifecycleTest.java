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

    @Test
    void acceptsATotalTimeJustBelowTheIdleDelay() {
        assertDoesNotThrow(() -> Lifecycle.requireIdleAboveTotal(IDLE.minusMillis(1), IDLE));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    void ENT_02_S3_refusesATotalTimeThatReachesTheIdleDelay(long excess) {
        IllegalStateException refusal = assertThrows(IllegalStateException.class,
                () -> Lifecycle.requireIdleAboveTotal(IDLE.plusMillis(excess), IDLE));
        assertTrue(refusal.getMessage().contains("heimdall.admission.max-total"), refusal.getMessage());
        assertTrue(refusal.getMessage().contains("quarkus.http.idle-timeout"), refusal.getMessage());
    }
}
