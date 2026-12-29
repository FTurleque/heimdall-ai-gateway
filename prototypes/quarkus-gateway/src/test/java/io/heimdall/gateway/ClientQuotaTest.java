package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientQuota;
import io.heimdall.gateway.domain.GatewayFailure;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Quota of each application, on a clock the test moves. */
class ClientQuotaTest {

    private static final long HOUR = Duration.ofHours(1).toNanos();
    private static final Client ARGOS = TestClients.client("argos", TestClients.COMMON);
    private static final Client MINOS = TestClients.client("minos", TestClients.COMMON);
    private static final Client SMALL = TestClients.client("small", new ClientLimits(4, 2));

    /** Close to the overflow of a {@code long}, where a monotonic clock may be: only differences count. */
    private long now = Long.MAX_VALUE - HOUR / 2;
    private final ClientQuota quota = new ClientQuota(() -> now);

    @Test
    void ISO_01_S1_admitsTheSixHundredthRequestAndRefusesTheNext() {
        reserve(ARGOS, 599);
        assertDoesNotThrow(() -> quota.reserve(ARGOS));
        assertExhausted(ARGOS);
        assertExhausted(ARGOS);
    }

    @Test
    void countsEachApplicationApart() {
        reserve(ARGOS, 600);
        assertExhausted(ARGOS);
        reserve(MINOS, 600);
        assertExhausted(MINOS);
    }

    @Test
    void appliesTheQuotaOfEachApplication() {
        reserve(SMALL, 2);
        assertExhausted(SMALL);
        reserve(ARGOS, 3);
    }

    @Test
    void ISO_01_S2_opensAnotherHourWhenTheOneOfTheFirstRequestIsOver() {
        now += HOUR / 4;
        quota.reserve(SMALL);
        now += HOUR - 1;
        quota.reserve(SMALL);
        assertExhausted(SMALL);
        now += 1;
        reserve(SMALL, 2);
        assertExhausted(SMALL);
        now += HOUR - 1;
        assertExhausted(SMALL);
        now += 1;
        quota.reserve(SMALL);
    }

    @Test
    void OBS_05_S1_tellsTheSecondsLeftBeforeTheHourOfTheApplicationEnds() {
        reserve(SMALL, 2);
        assertEquals(3_600, secondsLeft(SMALL));
        now += Duration.ofSeconds(600).toNanos();
        assertEquals(3_000, secondsLeft(SMALL));
    }

    @Test
    void OBS_05_roundsTheSecondsUpSoThatTheDelayReachesTheNextHour() {
        reserve(SMALL, 2);
        now += Duration.ofSeconds(600).toNanos() + 1;
        assertEquals(3_000, secondsLeft(SMALL));
        now += HOUR - Duration.ofSeconds(600).toNanos() - 2;
        assertEquals(1, secondsLeft(SMALL));
        now += Duration.ofSeconds(1).toNanos();
        quota.reserve(SMALL);
    }

    @Test
    void OBS_05_countsTheSecondsOfEachApplicationFromItsOwnHour() {
        Client other = TestClients.client("other", new ClientLimits(4, 1));
        reserve(SMALL, 2);
        now += Duration.ofSeconds(600).toNanos();
        quota.reserve(other);
        assertEquals(3_000, secondsLeft(SMALL));
        assertEquals(3_600, secondsLeft(other));
    }

    @Test
    void ISO_01_S3_aReservationGivenBackIsNotCounted() {
        quota.reserve(SMALL);
        quota.reserve(SMALL).giveBack();
        quota.reserve(SMALL);
        assertExhausted(SMALL);
    }

    @Test
    void aRefusedFirstRequestDoesNotOpenTheHour() {
        quota.reserve(SMALL).giveBack();
        now += HOUR - 1;
        reserve(SMALL, 2);
        now += 1;
        assertExhausted(SMALL);
    }

    @Test
    void aRefusalAmongOthersLeavesTheHourOpen() {
        quota.reserve(SMALL);
        quota.reserve(SMALL).giveBack();
        now += HOUR;
        reserve(SMALL, 2);
        assertExhausted(SMALL);
    }

    @Test
    void aReservationOfAnEndedHourDoesNotAddToTheNext() {
        ClientQuota.Reservation late = quota.reserve(SMALL);
        now += HOUR;
        reserve(SMALL, 2);
        late.giveBack();
        assertExhausted(SMALL);
    }

    @Test
    @Timeout(10)
    void simultaneousRequestsShareTheExactQuota() throws InterruptedException {
        Client refused = TestClients.client("refused", new ClientLimits(4, 700));
        AtomicInteger admitted = new AtomicInteger();
        List<GatewayFailure.Code> refusals = new CopyOnWriteArrayList<>();
        List<Thread> requests = new ArrayList<>();
        for (int i = 0; i < 700; i++) {
            requests.add(Thread.ofVirtual().start(() -> {
                quota.reserve(refused).giveBack();
                try {
                    quota.reserve(ARGOS);
                    admitted.incrementAndGet();
                } catch (GatewayFailure exhausted) {
                    refusals.add(exhausted.code());
                }
            }));
        }
        for (Thread request : requests) {
            request.join();
        }
        assertEquals(600, admitted.get());
        assertEquals(Collections.nCopies(100, GatewayFailure.Code.QUOTA_EXHAUSTED), refusals);
        reserve(refused, 700);
        assertExhausted(refused);
    }

    private void reserve(Client client, int count) {
        for (int i = 0; i < count; i++) {
            quota.reserve(client);
        }
    }

    private long secondsLeft(Client client) {
        return assertThrows(GatewayFailure.class, () -> quota.reserve(client)).retryAfterSeconds().orElseThrow();
    }

    private void assertExhausted(Client client) {
        assertEquals(GatewayFailure.Code.QUOTA_EXHAUSTED, assertThrows(GatewayFailure.class, () -> quota.reserve(client)).code());
    }
}
