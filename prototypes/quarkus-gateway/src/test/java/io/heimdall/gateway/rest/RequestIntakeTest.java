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
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.Response;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** One line and one count for each end of a request, without a server nor an engine. */
class RequestIntakeTest {

    private static final Client ARGOS = new Client("argos", Set.of(Operations.SUMMARY), new ClientLimits(4, 600));
    private static final Client MINOS = new Client("minos", Set.of(Operations.VECTORS), new ClientLimits(4, 600));

    private final ClientPolicy policy = new ClientPolicy(List.of(new DeclaredToken("argos", "jeton-argos", ARGOS, TokenRank.CURRENT),
            new DeclaredToken("argos-next", "jeton-argos-suivant", ARGOS, TokenRank.NEXT),
            new DeclaredToken("minos", "jeton-minos", MINOS, TokenRank.CURRENT)));
    private final RecordingLogger log = new RecordingLogger();
    private final RequestMetrics metrics = new RequestMetrics(Instant.EPOCH);
    private final RequestIntake intake = new RequestIntake(log, metrics, Operations.SUMMARY, "profile=essai");

    @Test
    void OBS_01_S1_countsEachOutcomeOfAnApplicationOnce() {
        assertEquals(200, receive("jeton-argos", this::served).getStatus());
        assertEquals(400, receive("jeton-argos", failing(new GatewayFailure(Code.INVALID_INPUT))).getStatus());
        assertEquals(429, receive("jeton-argos", failing(new GatewayFailure(Code.BUSY))).getStatus());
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
        assertEquals(499, receive("jeton-argos", request -> {
            throw new InterruptedException();
        }).getStatus());
        assertEquals(List.of(new Measure("argos", "summary", RequestMetrics.CANCELLED, 1)), metrics.snapshot().requests());
    }

    @Test
    void countsAMissingRightUnderTheApplicationItsTokenDesignates() {
        assertEquals(403, receive("jeton-minos", this::served).getStatus());
        assertEquals(List.of(new Measure("minos", "summary", "FORBIDDEN", 1)), metrics.snapshot().requests());
    }

    @Test
    void addsUpTheTwoTokensOfAnApplication() {
        receive("jeton-argos", this::served);
        receive("jeton-argos-suivant", this::served);
        assertEquals(List.of(new Measure("argos", "summary", "OK", 2)), metrics.snapshot().requests());
    }

    @Test
    void OBS_05_writesTheDelayOfAnExhaustedQuotaOnly() {
        assertEquals("3000", receive("jeton-argos", failing(GatewayFailure.quotaExhausted(3_000))).getHeaderString("Retry-After"));
        assertNull(receive("jeton-argos", failing(new GatewayFailure(Code.BUSY))).getHeaderString("Retry-After"));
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
        return intake.receive("Bearer " + token, routing(), presented -> policy.authorize(presented, Operations.SUMMARY), operation);
    }

    /** A connection that stays open. */
    private static RoutingContext routing() {
        HttpServerResponse response = fake(HttpServerResponse.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "closed" -> false;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        return fake(RoutingContext.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "response" -> response;
            case "addEndHandler" -> 0;
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }

    private static <T> T fake(Class<T> type, InvocationHandler behaviour) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, behaviour));
    }
}
