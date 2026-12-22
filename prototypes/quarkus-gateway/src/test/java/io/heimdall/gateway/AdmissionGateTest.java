package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.SummaryFailure;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class AdmissionGateTest {

    private static final Duration LONG = Duration.ofSeconds(5);

    /** A virtual thread in a timed wait reports one or the other, depending on the JDK 21 update. */
    private static final Set<Thread.State> PARKED = EnumSet.of(Thread.State.WAITING, Thread.State.TIMED_WAITING);

    @Test
    void refusesImmediatelyWhenTheQueueIsFull() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1, 1);
        try (AdmissionGate.Permit running = gate.acquire(LONG)) {
            Thread waiting = Thread.ofVirtual().start(() -> acquireAndRelease(gate));
            awaitQueued(gate, waiting, 1);
            long start = System.nanoTime();
            SummaryFailure failure = assertThrows(SummaryFailure.class, () -> gate.acquire(LONG));
            assertEquals(SummaryFailure.Code.BUSY, failure.code());
            assertTrue(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(1));
            running.close();
            waiting.join();
        }
        assertIdle(gate);
    }

    @Test
    void refusesWhenTheWaitExpiresAndFreesThePlace() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1, 1);
        try (AdmissionGate.Permit running = gate.acquire(LONG)) {
            assertThrows(SummaryFailure.class, () -> gate.acquire(Duration.ofMillis(20)));
            assertEquals(0, gate.queued());
            assertEquals(1, gate.active());
        }
        assertIdle(gate);
    }

    @Test
    void cancelledWaiterFreesItsPlace() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1, 1);
        try (AdmissionGate.Permit running = gate.acquire(LONG)) {
            Thread waiting = Thread.ofVirtual().start(() -> acquireAndRelease(gate));
            awaitQueued(gate, waiting, 1);
            waiting.interrupt();
            waiting.join();
            assertEquals(0, gate.queued());
        }
        assertIdle(gate);
    }

    @Test
    void servesWaitersInArrivalOrder() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1, 4);
        List<Integer> order = Collections.synchronizedList(new ArrayList<>());
        List<Thread> threads = new ArrayList<>();
        try (AdmissionGate.Permit running = gate.acquire(LONG)) {
            for (int i = 0; i < 4; i++) {
                int rank = i;
                threads.add(Thread.ofVirtual().start(() -> {
                    try (AdmissionGate.Permit permit = gate.acquire(LONG)) {
                        order.add(rank);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
                awaitQueued(gate, threads.get(i), i + 1);
            }
        }
        for (Thread thread : threads) {
            thread.join();
        }
        assertEquals(List.of(0, 1, 2, 3), order);
        assertIdle(gate);
    }

    @Test
    void closingTwiceReleasesOneSlot() throws InterruptedException {
        AdmissionGate gate = new AdmissionGate(1, 0);
        AdmissionGate.Permit permit = gate.acquire(LONG);
        permit.close();
        permit.close();
        assertIdle(gate);
        try (AdmissionGate.Permit next = gate.acquire(LONG)) {
            assertThrows(SummaryFailure.class, () -> gate.acquire(LONG));
        }
    }

    @Test
    void rejectsMeaninglessLimits() {
        assertThrows(IllegalArgumentException.class, () -> new AdmissionGate(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new AdmissionGate(1, -1));
    }

    private static void acquireAndRelease(AdmissionGate gate) {
        try (AdmissionGate.Permit permit = gate.acquire(LONG)) {
            assertEquals(1, gate.active());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** The gate counts a waiter before the semaphore queues it: only a parked thread is in the queue. */
    private static void awaitQueued(AdmissionGate gate, Thread waiter, int expected) throws InterruptedException {
        while (gate.queued() != expected || !PARKED.contains(waiter.getState())) {
            Thread.sleep(2);
        }
    }

    private static void assertIdle(AdmissionGate gate) {
        assertEquals(0, gate.active());
        assertEquals(0, gate.queued());
    }
}
