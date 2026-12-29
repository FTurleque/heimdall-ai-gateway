package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.AdmissionGate;
import io.heimdall.gateway.domain.AdmissionGate.Permit;
import io.heimdall.gateway.domain.AdmissionGate.Place;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.GatewayFailure;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Queues and turns of the admission. A wait of {@link Duration#ZERO} succeeds only when the slot is already given, so
 * that the order of service shows without any delay.
 */
@Timeout(20)
class AdmissionGateTest {

    private static final Duration LONG = Duration.ofSeconds(10);
    private static final Client ARGOS = TestClients.client("argos", TestClients.COMMON);
    private static final Client MINOS = TestClients.client("minos", TestClients.COMMON);
    private static final Client JARVIS = TestClients.client("jarvis", TestClients.COMMON);

    /** A virtual thread in a timed wait reports one or the other, depending on the JDK 21 update. */
    private static final Set<Thread.State> PARKED = EnumSet.of(Thread.State.WAITING, Thread.State.TIMED_WAITING);

    private final AdmissionGate gate = new AdmissionGate(1);

    @Test
    void givesAFreeSlotAtOnce() throws InterruptedException {
        try (Permit running = gate.enter(ARGOS).await(Duration.ZERO)) {
            assertEquals(1, gate.active());
            assertEquals(0, gate.queued());
        }
        assertIdle();
    }

    @Test
    void ISO_03_S1_refusesTheFifthWaitingRequestOfAnApplicationOnly() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        for (int waiting = 1; waiting <= 4; waiting++) {
            gate.enter(ARGOS);
            assertEquals(waiting, gate.queued());
        }
        assertBusy(() -> gate.enter(ARGOS));
        assertEquals(4, gate.queued());
        Place neighbour = gate.enter(MINOS);
        assertEquals(5, gate.queued());
        assertBusy(() -> gate.enter(ARGOS));
        running.close();
        neighbour.await(Duration.ZERO).close();
    }

    @Test
    void appliesTheQueueOfEachApplication() throws InterruptedException {
        Client none = TestClients.client("none", new ClientLimits(0, 600));
        Client one = TestClients.client("one", new ClientLimits(1, 600));
        try (Permit running = gate.enter(none).await(Duration.ZERO)) {
            assertBusy(() -> gate.enter(none));
            gate.enter(one);
            assertBusy(() -> gate.enter(one));
        }
    }

    @Test
    void ISO_02_S1_servesWaitingApplicationsInTurnAndEachQueueInArrivalOrder() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        List<Place> argos = enter(ARGOS, 4);
        List<Place> minos = enter(MINOS, 2);
        running.close();
        for (Place next : List.of(minos.get(0), argos.get(0), minos.get(1), argos.get(1), argos.get(2), argos.get(3))) {
            assertEquals(1, gate.active());
            next.await(Duration.ZERO).close();
        }
        assertIdle();
    }

    @Test
    void servesTheOccasionalApplicationNextWhileTheOtherKeepsItsQueueFull() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        List<Place> argos = new ArrayList<>(enter(ARGOS, 4));
        for (int round = 0; round < 3; round++) {
            Place minos = gate.enter(MINOS);
            running.close();
            minos.await(Duration.ZERO).close();
            running = argos.removeFirst().await(Duration.ZERO);
            argos.add(gate.enter(ARGOS));
        }
        assertEquals(4, gate.queued());
    }

    @Test
    void settlesATieByTheOrderOfTheFirstRequestThenServesTheOneServedTheLongestAgo() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        Place jarvis = gate.enter(JARVIS);
        Place minos = gate.enter(MINOS);
        Place argos = gate.enter(ARGOS);
        running.close();
        Permit first = jarvis.await(Duration.ZERO);
        Place jarvisAgain = gate.enter(JARVIS);
        first.close();
        minos.await(Duration.ZERO).close();
        argos.await(Duration.ZERO).close();
        jarvisAgain.await(Duration.ZERO).close();
        assertIdle();
    }

    @Test
    void ISO_03_S2_aServedOrAbandonedRequestGivesItsPlaceBack() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        List<Place> waiting = enter(ARGOS, 4);
        assertBusy(() -> waiting.get(1).await(Duration.ZERO));
        assertEquals(3, gate.queued());
        gate.enter(ARGOS);
        assertBusy(() -> gate.enter(ARGOS));
        running.close();
        waiting.get(0).await(Duration.ZERO);
        gate.enter(ARGOS);
        assertBusy(() -> gate.enter(ARGOS));
    }

    @Test
    void refusesWhenTheWaitExpiresAndFreesThePlace() throws InterruptedException {
        try (Permit running = gate.enter(ARGOS).await(Duration.ZERO)) {
            assertBusy(() -> gate.enter(MINOS).await(Duration.ofMillis(20)));
            assertEquals(0, gate.queued());
            assertEquals(1, gate.active());
        }
        assertIdle();
    }

    @Test
    void wakesTheWaiterWhenItsTurnComes() throws Exception {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        FutureTask<Integer> served = service(MINOS, LONG);
        Thread waiting = Thread.ofVirtual().start(served);
        awaitParked(waiting);
        running.close();
        assertEquals(1, served.get());
        assertIdle();
    }

    @Test
    void cancelledWaiterFreesItsPlace() throws InterruptedException {
        try (Permit running = gate.enter(ARGOS).await(Duration.ZERO)) {
            FutureTask<Integer> cancelled = service(ARGOS, LONG);
            Thread waiting = Thread.ofVirtual().start(cancelled);
            awaitParked(waiting);
            waiting.interrupt();
            assertInstanceOf(InterruptedException.class, assertThrows(ExecutionException.class, cancelled::get).getCause());
            assertEquals(0, gate.queued());
            assertEquals(1, gate.active());
        }
        assertIdle();
    }

    @Test
    void aRequestCancelledAsItsTurnComesHandsTheSlotToTheNext() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        Place cancelled = gate.enter(MINOS);
        Place next = gate.enter(ARGOS);
        running.close();
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> cancelled.await(LONG));
        assertEquals(1, gate.active());
        assertEquals(0, gate.queued());
        next.await(Duration.ZERO).close();
        assertIdle();
    }

    /**
     * The slot is freed while the wait expires: it is either kept by the waiter or left free, never lost nor doubled.
     * Each round asserts it whatever its outcome, so a slow machine only runs fewer rounds.
     */
    @Test
    void aWaitThatExpiresAsItsTurnComesNeitherLosesNorDoublesTheSlot() throws Exception {
        long end = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        CyclicBarrier start = new CyclicBarrier(2);
        try (ExecutorService closer = Executors.newSingleThreadExecutor()) {
            for (int round = 0; round < 3_000 && System.nanoTime() < end; round++) {
                Permit running = gate.enter(ARGOS).await(Duration.ZERO);
                Place expiring = gate.enter(MINOS);
                Future<?> closing = closer.submit(() -> {
                    start.await();
                    running.close();
                    return null;
                });
                start.await();
                try (Permit late = expiring.await(Duration.ofNanos(round % 300 * 100L))) {
                    assertEquals(1, gate.active());
                } catch (GatewayFailure expired) {
                    assertEquals(GatewayFailure.Code.BUSY, expired.code());
                }
                closing.get();
                assertIdle();
            }
        }
    }

    @Test
    void theGatewayItselfHasItsOwnTurnOutsideTheQueuesOfTheApplications() throws InterruptedException {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        List<Place> argos = enter(ARGOS, 4);
        Thread warmUp = Thread.ofVirtual().start(() -> {
            try {
                gate.acquire(LONG).close();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        awaitParked(warmUp);
        assertEquals(5, gate.queued());
        running.close();
        warmUp.join();
        argos.get(0).await(LONG).close();
        assertEquals(2, gate.queued());
    }

    @Test
    void theGatewayItselfWaitsWithinItsBound() throws InterruptedException {
        try (Permit running = gate.enter(ARGOS).await(Duration.ZERO)) {
            assertBusy(() -> gate.acquire(Duration.ZERO));
        }
        assertIdle();
        gate.acquire(Duration.ZERO).close();
        assertIdle();
    }

    /** A count of nanoseconds holds neither duration: about 547 years. */
    @ParameterizedTest
    @ValueSource(longs = {200_000, -200_000})
    void anExtremeWaitTakesAFreeSlotThenGivesItBack(long days) throws InterruptedException {
        gate.enter(ARGOS).await(Duration.ofDays(days)).close();
        assertIdle();
        gate.acquire(Duration.ofDays(days)).close();
        assertIdle();
    }

    @Test
    void anExtremeNegativeWaitIsAWaitOfNothing() throws InterruptedException {
        Duration past = Duration.ofDays(-200_000);
        try (Permit running = gate.enter(ARGOS).await(Duration.ZERO)) {
            assertBusy(() -> gate.enter(MINOS).await(past));
            assertBusy(() -> gate.acquire(past));
            assertEquals(0, gate.queued());
            assertEquals(1, gate.active());
        }
        assertIdle();
    }

    @Test
    void anExtremeWaitLastsUntilTheTurnComes() throws Exception {
        Permit running = gate.enter(ARGOS).await(Duration.ZERO);
        FutureTask<Integer> served = service(MINOS, Duration.ofDays(200_000));
        Thread waiting = Thread.ofVirtual().start(served);
        awaitParked(waiting);
        assertEquals(1, gate.queued());
        running.close();
        assertEquals(1, served.get());
        assertIdle();
    }

    @Test
    void closingTwiceReleasesOneSlot() throws InterruptedException {
        Permit permit = gate.enter(ARGOS).await(Duration.ZERO);
        permit.close();
        permit.close();
        assertIdle();
        try (Permit next = gate.enter(ARGOS).await(Duration.ZERO)) {
            assertBusy(() -> gate.enter(MINOS).await(Duration.ZERO));
        }
    }

    @Test
    void runsAsManyRequestsAsItHasSlots() throws InterruptedException {
        AdmissionGate two = new AdmissionGate(2);
        try (Permit first = two.enter(ARGOS).await(Duration.ZERO); Permit second = two.enter(ARGOS).await(Duration.ZERO)) {
            assertEquals(2, two.active());
            assertBusy(() -> two.enter(ARGOS).await(Duration.ZERO));
        }
        assertEquals(0, two.active());
    }

    @Test
    void rejectsMeaninglessLimits() {
        assertThrows(IllegalArgumentException.class, () -> new AdmissionGate(0));
        assertThrows(IllegalArgumentException.class, () -> new ClientLimits(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ClientLimits(0, 0));
        assertEquals(new ClientLimits(0, 1), new ClientLimits(0, 1));
    }

    private List<Place> enter(Client client, int count) {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            places.add(gate.enter(client));
        }
        return places;
    }

    /** Waits for the slot in the thread that runs it, then frees it. Gives the active requests seen meanwhile, or the failure of the wait. */
    private FutureTask<Integer> service(Client client, Duration maxWait) {
        return new FutureTask<>(() -> {
            try (Permit served = gate.enter(client).await(maxWait)) {
                return gate.active();
            }
        });
    }

    private static void awaitParked(Thread waiter) throws InterruptedException {
        while (!PARKED.contains(waiter.getState())) {
            Thread.sleep(2);
        }
    }

    private static void assertBusy(Executable request) {
        assertEquals(GatewayFailure.Code.BUSY, assertThrows(GatewayFailure.class, request).code());
    }

    private void assertIdle() {
        assertEquals(0, gate.active());
        assertEquals(0, gate.queued());
    }
}
