package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.application.InstructionMeter;
import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.InstructionProbe;
import io.heimdall.gateway.domain.ModelProfile;
import java.time.Duration;
import java.util.OptionalInt;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** One measure at a time, in the active slot, whose result alone is kept (PRS-08, PRS-09). */
@Timeout(10)
class InstructionMeterTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final Duration PERIOD = Duration.ofSeconds(30);
    /** The clock overflows during the first period: only differences count. */
    private static final long START = Long.MAX_VALUE - PERIOD.toNanos() / 2;
    private static final ModelProfile PROFILE = TestProfiles.embedded("essai", "essai:0.1.0", 4_096, 256);
    private static final ModelProfile OTHER = TestProfiles.embedded("autre", "essai:0.1.0", 4_096, 256);

    private final AdmissionGate gate = new AdmissionGate(1);
    private final StubProbe probe = new StubProbe();
    private final AtomicLong now = new AtomicLong(START);
    /** Runs at the next reading of the clock, once. */
    private final AtomicReference<Runnable> atNextReading = new AtomicReference<>();
    private final InstructionMeter meter = new InstructionMeter(probe, gate, ENOUGH, PERIOD, this::readClock);

    /** Counts 1,234 tokens, or fails, once a test lets its answer go. */
    private final class StubProbe implements InstructionProbe {

        final AtomicInteger measures = new AtomicInteger();
        final Semaphore answers = new Semaphore(0);
        final CountDownLatch interrupted = new CountDownLatch(1);
        volatile Code failure;
        volatile int activeDuringMeasure;

        @Override
        public int count(ModelProfile profile, Duration remaining) throws InterruptedException {
            assertEquals(ENOUGH, remaining);
            activeDuringMeasure = gate.active();
            measures.incrementAndGet();
            try {
                answers.acquire();
            } catch (InterruptedException e) {
                interrupted.countDown();
                throw e;
            }
            if (failure != null) {
                throw new GatewayFailure(failure);
            }
            return 1_234;
        }
    }

    @AfterEach
    void stop() {
        meter.close();
    }

    @Test
    void PRS_09_S1_runsOneMeasureForSeveralRequestsThenKeepsItsCount() throws InterruptedException {
        assertEquals(OptionalInt.empty(), meter.tokens(PROFILE));
        meter.request(PROFILE);
        await(() -> probe.measures.get() == 1);
        meter.request(PROFILE);
        meter.request(OTHER);
        assertEquals(1, probe.activeDuringMeasure);
        assertEquals(OptionalInt.empty(), meter.tokens(PROFILE));
        probe.answers.release(5);
        await(() -> meter.tokens(PROFILE).isPresent());
        assertEquals(1_234, meter.tokens(PROFILE).getAsInt());
        assertEquals(OptionalInt.empty(), meter.tokens(OTHER));
        await(() -> gate.active() == 0);
        assertEquals(1, probe.measures.get());
        // Repeated until taken: the end of a measure frees the slot just before it accepts another profile.
        await(() -> {
            meter.request(OTHER);
            return meter.tokens(OTHER).isPresent();
        });
        assertEquals(2, probe.measures.get());
    }

    @Test
    void waitsForTheActiveSlotOfTheRequestThatAsksForIt() throws InterruptedException {
        probe.answers.release();
        try (AdmissionGate.Permit request = gate.acquire(Duration.ZERO)) {
            meter.request(PROFILE);
            await(() -> gate.queued() == 1);
            assertEquals(0, probe.measures.get());
        }
        await(() -> meter.tokens(PROFILE).isPresent());
    }

    @Test
    void PRS_09_S3_S5_keepsNothingFromAFailureFreesTheSlotAndMeasuresAgainAfterThePeriod() throws InterruptedException {
        probe.answers.release(5);
        int measures = 0;
        for (Code cause : new Code[] {Code.CONTEXT_LIMIT, Code.CONTEXT_LIMIT, Code.TIMEOUT}) {
            probe.failure = cause;
            measure(PROFILE);
            measures++;
            assertEquals(measures, probe.measures.get());
            assertEquals(OptionalInt.empty(), meter.tokens(PROFILE));
            assertEquals(0, gate.active());
            now.addAndGet(PERIOD.toNanos() - 1);
            measure(PROFILE);
            assertEquals(measures, probe.measures.get(), "measured again before the end of the period");
            now.incrementAndGet();
        }
        probe.failure = null;
        measure(PROFILE);
        measure(PROFILE);
        assertEquals(4, probe.measures.get());
        assertEquals(1_234, meter.tokens(PROFILE).getAsInt());
    }

    /** The period runs from the end of the failed measure, however long it lasted. */
    @Test
    void PRS_09_S3_countsThePeriodFromTheEndOfTheMeasure() throws InterruptedException {
        probe.failure = Code.TIMEOUT;
        meter.request(PROFILE);
        await(() -> probe.measures.get() == 1);
        now.addAndGet(PERIOD.toNanos());
        probe.answers.release(2);
        meter.awaitCount(PROFILE);
        measure(PROFILE);
        assertEquals(1, probe.measures.get());
    }

    @Test
    void PRS_09_S6_theFailureOfAProfileDelaysNoOther() throws InterruptedException {
        probe.answers.release(2);
        probe.failure = Code.UNAVAILABLE;
        measure(PROFILE);
        probe.failure = null;
        measure(OTHER);
        assertEquals(2, probe.measures.get());
        assertEquals(1_234, meter.tokens(OTHER).getAsInt());
        assertEquals(OptionalInt.empty(), meter.tokens(PROFILE));
    }

    /** The clock is read before the refused request could take the place of the only measure in progress. */
    @Test
    void PRS_09_S6_aRequestRefusedDuringThePeriodLeavesTheMeasureToAnotherProfile() throws InterruptedException {
        probe.answers.release(2);
        probe.failure = Code.UNAVAILABLE;
        measure(PROFILE);
        probe.failure = null;
        atNextReading.set(() -> measureAtOnce(OTHER));
        measure(PROFILE);
        assertEquals(1_234, meter.tokens(OTHER).orElseThrow());
        assertEquals(2, probe.measures.get());
    }

    /** A wait for the active slot that expires is a failure like any other. */
    @Test
    void PRS_09_S3_S5_waitsForThePeriodAfterAnExpiredWaitForTheSlot() throws InterruptedException {
        probe.answers.release();
        try (InstructionMeter hurried = new InstructionMeter((profile, remaining) -> probe.count(profile, ENOUGH), gate, Duration.ofMillis(1),
                PERIOD, this::readClock)) {
            try (AdmissionGate.Permit request = gate.acquire(Duration.ZERO)) {
                hurried.request(PROFILE);
                hurried.awaitCount(PROFILE);
            }
            hurried.request(PROFILE);
            hurried.awaitCount(PROFILE);
            assertEquals(0, probe.measures.get());
            now.addAndGet(PERIOD.toNanos());
            hurried.request(PROFILE);
            hurried.awaitCount(PROFILE);
            assertEquals(1_234, hurried.tokens(PROFILE).orElseThrow());
        }
    }

    /** Neither duration fits a count of nanoseconds. */
    @Test
    void PRS_09_S3_countsWithExtremeDelaysAndNeverMeasuresAgainDuringTheLongestPeriod() throws InterruptedException {
        Duration extreme = Duration.ofDays(200_000);
        probe.answers.release(2);
        try (InstructionMeter patient = new InstructionMeter((profile, remaining) -> probe.count(profile, ENOUGH), gate, extreme, extreme,
                this::readClock)) {
            probe.failure = Code.UNAVAILABLE;
            patient.request(PROFILE);
            patient.awaitCount(PROFILE);
            now.addAndGet(Duration.ofDays(100_000).toNanos());
            patient.request(PROFILE);
            patient.awaitCount(PROFILE);
            assertEquals(1, probe.measures.get());
            probe.failure = null;
            patient.request(OTHER);
            patient.awaitCount(OTHER);
            assertEquals(1_234, patient.tokens(OTHER).orElseThrow());
            // The count is published before the measure frees the slot.
            await(() -> gate.active() == 0);
        }
    }

    /** The second request reads the clock after the period, and starts only once the measure of the first one has failed. */
    @Test
    void PRS_09_S5_runsOneMeasureForTwoRequestsAtTheEndOfThePeriod() throws InterruptedException {
        probe.answers.release(3);
        probe.failure = Code.UNAVAILABLE;
        measure(PROFILE);
        now.addAndGet(PERIOD.toNanos());
        atNextReading.set(() -> measureAtOnce(PROFILE));
        measure(PROFILE);
        assertEquals(2, probe.measures.get());
    }

    @Test
    void closeInterruptsTheMeasureFreesTheSlotAndStartsNoOther() throws InterruptedException {
        meter.request(PROFILE);
        await(() -> probe.measures.get() == 1);
        meter.close();
        probe.interrupted.await();
        await(() -> gate.active() == 0);
        probe.answers.release(5);
        measure(PROFILE);
        assertEquals(1, probe.measures.get());
        assertFalse(meter.tokens(PROFILE).isPresent());
    }

    @Test
    void tellsWhetherTheMeasureInProgressGaveTheCount() throws InterruptedException {
        assertFalse(meter.awaitCount(PROFILE), "nothing runs");
        meter.request(PROFILE);
        await(() -> probe.measures.get() == 1);
        assertFalse(meter.awaitCount(ModelProfile.base("local:7b", 4_096, 256)), "no instruction of its own to wait for");
        probe.answers.release();
        await(() -> meter.tokens(PROFILE).isPresent());
        assertFalse(meter.awaitCount(PROFILE), "already counted");
    }

    @Test
    void waitsForTheEndOfTheMeasure() throws InterruptedException {
        Thread waiting = Thread.currentThread();
        meter.request(PROFILE);
        await(() -> probe.measures.get() == 1);
        Thread.ofVirtual().start(() -> {
            while (waiting.getState() != Thread.State.WAITING) {
                Thread.onSpinWait();
            }
            probe.answers.release();
        });
        assertTrue(meter.awaitCount(PROFILE));
        assertEquals(1_234, meter.tokens(PROFILE).getAsInt());
    }

    @Test
    void anInterruptedCallerStopsWaiting() throws InterruptedException {
        meter.request(PROFILE);
        await(() -> probe.measures.get() == 1);
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> meter.awaitCount(PROFILE));
        assertEquals(OptionalInt.empty(), meter.tokens(PROFILE));
    }

    private long readClock() {
        long read = now.get();
        Runnable event = atNextReading.getAndSet(null);
        if (event != null) {
            event.run();
        }
        return read;
    }

    /** Asks for a measure and waits for its end. */
    private void measure(ModelProfile profile) throws InterruptedException {
        meter.request(profile);
        meter.awaitCount(profile);
    }

    private void measureAtOnce(ModelProfile profile) {
        try {
            measure(profile);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + ENOUGH.toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "condition not met in time");
            Thread.sleep(2);
        }
    }
}
