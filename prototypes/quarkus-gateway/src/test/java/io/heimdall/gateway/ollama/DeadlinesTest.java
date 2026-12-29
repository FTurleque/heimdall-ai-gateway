package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A deadline keeps its side of the present for any duration, even one that a count of nanoseconds cannot hold. */
class DeadlinesTest {

    /** A count of nanoseconds holds 106,751 days at most. */
    @ParameterizedTest
    @ValueSource(longs = {1, 100_000, 200_000})
    void leavesTimeUntilADeadlineAheadHoweverFar(long days) {
        Duration left = Deadlines.until(Deadlines.in(Duration.ofDays(days)));
        assertTrue(left.compareTo(Duration.ofDays(Math.min(days, 106_751)).minusMinutes(1)) > 0, left.toString());
        assertTrue(left.compareTo(Duration.ofDays(days)) <= 0, left.toString());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, -100_000, -200_000})
    void leavesNoTimeAfterADeadlineHoweverOld(long days) {
        long deadline = Deadlines.in(Duration.ofDays(days));
        assertEquals(Code.TIMEOUT, assertThrows(GatewayFailure.class, () -> Deadlines.until(deadline)).code());
    }

    @Test
    void countsABriefDurationFromThePresent() {
        Duration left = Deadlines.until(Deadlines.in(Duration.ofSeconds(30)));
        assertTrue(left.compareTo(Duration.ofSeconds(20)) > 0 && left.compareTo(Duration.ofSeconds(30)) <= 0, left.toString());
    }
}
