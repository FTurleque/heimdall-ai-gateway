package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.heimdall.gateway.application.RequestMetrics;
import io.heimdall.gateway.application.RequestMetrics.Measure;
import io.heimdall.gateway.domain.Client;
import io.heimdall.gateway.domain.ClientLimits;
import io.heimdall.gateway.domain.ClientPolicy;
import io.heimdall.gateway.domain.DeclaredToken;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.Operations;
import io.heimdall.gateway.domain.TokenRank;
import jakarta.ws.rs.core.Response;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** One line and one count for each end of a request, without a server nor an engine. */
class RequestIntakeTest {

    private static final Client ARGOS = new Client("argos", Set.of(Operations.SUMMARY), new ClientLimits(4, 600));
    private static final Client MINOS = new Client("minos", Set.of(Operations.VECTORS), new ClientLimits(4, 600));

    private static final String ARGOS_TOKEN = "jeton-argos-jeton-argos-jeton-argos";
    private static final String ARGOS_NEXT = "jeton-argos-suivant-jeton-argos-suivant";
    private static final String MINOS_TOKEN = "jeton-minos-jeton-minos-jeton-minos";

    private final ClientPolicy policy = new ClientPolicy(List.of(new DeclaredToken("argos", ARGOS_TOKEN, ARGOS, TokenRank.CURRENT),
            new DeclaredToken("argos-next", ARGOS_NEXT, ARGOS, TokenRank.NEXT),
            new DeclaredToken("minos", MINOS_TOKEN, MINOS, TokenRank.CURRENT)));
    private final RecordingLogger log = new RecordingLogger();
    private final RequestMetrics metrics = new RequestMetrics(Instant.EPOCH);
    private final RequestIntake intake = new RequestIntake(log, metrics, Operations.SUMMARY, "profile=essai");

    @Test
    void OBS_01_S1_countsEachOutcomeOfAnApplicationOnce() {
        assertEquals(200, receive(ARGOS_TOKEN, this::served).getStatus());
        assertEquals(400, receive(ARGOS_TOKEN, failing(new GatewayFailure(Code.INVALID_INPUT))).getStatus());
        assertEquals(429, receive(ARGOS_TOKEN, failing(new GatewayFailure(Code.BUSY))).getStatus());
        assertEquals(List.of(new Measure("argos", "summary", "BUSY", 1), new Measure("argos", "summary", "INVALID_INPUT", 1),
                new Measure("argos", "summary", "OK", 1)), metrics.snapshot().requests());
        assertEquals(List.of("summary client=argos token=current profile=essai outcome=OK queued_ms=3 engine_ms=20",
                "summary client=argos token=current profile=essai outcome=INVALID_INPUT",
                "summary client=argos token=current profile=essai outcome=BUSY"), log.lines());
    }

    @Test
    void OBS_01_S2_countsAnUnknownTokenUnderNoApplicationWithoutItsContent() {
        assertEquals(401, receive("SENTINELLE-JETON", this::served).getStatus());
        assertEquals(List.of(new Measure(RequestMetrics.ANONYMOUS, "summary", "UNAUTHENTICATED", 1)), metrics.snapshot().requests());
        assertFalse(metrics.snapshot().toString().contains("SENTINELLE"));
    }

    @Test
    void OBS_01_S3_countsADepartureOnceApartFromAnyOther() {
        assertEquals(499, receive(ARGOS_TOKEN, request -> {
            throw new InterruptedException();
        }).getStatus());
        assertEquals(List.of(new Measure("argos", "summary", RequestMetrics.CANCELLED, 1)), metrics.snapshot().requests());
    }

    @Test
    void countsAMissingRightUnderTheApplicationItsTokenDesignates() {
        assertEquals(403, receive(MINOS_TOKEN, this::served).getStatus());
        assertEquals(List.of(new Measure("minos", "summary", "FORBIDDEN", 1)), metrics.snapshot().requests());
    }

    @Test
    void addsUpTheTwoTokensOfAnApplication() {
        receive(ARGOS_TOKEN, this::served);
        receive(ARGOS_NEXT, this::served);
        assertEquals(List.of(new Measure("argos", "summary", "OK", 2)), metrics.snapshot().requests());
    }

    @Test
    void OBS_05_writesTheDelayOfAnExhaustedQuotaOnly() {
        assertEquals("3000", receive(ARGOS_TOKEN, failing(GatewayFailure.quotaExhausted(3_000))).getHeaderString("Retry-After"));
        assertNull(receive(ARGOS_TOKEN, failing(new GatewayFailure(Code.BUSY))).getHeaderString("Retry-After"));
    }

    private Response served(RequestIntake.Accepted request) {
        intake.ended(request.recognised(), "profile=essai", RequestMetrics.OK,
                RequestIntake.durations(Duration.ofMillis(3), Duration.ofMillis(20)));
        return Response.ok().build();
    }

    private static RequestIntake.Operation<Response> failing(GatewayFailure failure) {
        return request -> {
            throw failure;
        };
    }

    private Response receive(String token, RequestIntake.Operation<Response> operation) {
        return intake.receive("Bearer " + token, Fakes.openConnection(), presented -> policy.authorize(presented, Operations.SUMMARY), operation);
    }
}
