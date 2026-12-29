package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.runtime.configuration.MemorySize;
import io.quarkus.vertx.http.runtime.filters.Filter;
import io.quarkus.vertx.http.runtime.filters.Filters;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.vertx.core.Promise;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpConnection;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Filters that bound a body before any resource reads it, in time and in size (ENT-01, ENT-02), without a connection. */
class RequestBoundsTest {

    private static final long LIMIT = 1_000;
    private static final long TIMER = 7;

    private final List<String> events = new ArrayList<>();
    private final Promise<Void> body = Promise.promise();
    private String declaredLength;
    private boolean ended;
    private long read;
    private Object expiry;
    private Object chunks;

    private final HttpServerRequest request = Fakes.fake(HttpServerRequest.class, (proxy, method, arguments) -> switch (method.getName()) {
        case "isEnded" -> ended;
        case "end" -> body.future();
        case "getHeader" -> declaredLength;
        case "bytesRead" -> read;
        case "handler" -> {
            chunks = arguments[0];
            yield proxy;
        }
        case "resume" -> logged("resume", proxy);
        case "connection" -> Fakes.fake(HttpConnection.class, (connection, called, none) -> logged(called.getName(), null));
        default -> throw new UnsupportedOperationException(method.getName());
    });
    private final HttpServerResponse response = Fakes.fake(HttpServerResponse.class, (proxy, method, arguments) -> switch (method.getName()) {
        case "setStatusCode" -> logged(arguments[0].toString(), proxy);
        case "putHeader" -> logged(arguments[0] + ": " + arguments[1], proxy);
        case "end" -> logged(arguments[0].toString().replaceAll("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}", "<id>"), null);
        default -> throw new UnsupportedOperationException(method.getName());
    });
    private final Vertx vertx = Fakes.fake(Vertx.class, (proxy, method, arguments) -> switch (method.getName()) {
        case "setTimer" -> {
            expiry = arguments[1];
            yield logged("timer " + arguments[0], TIMER);
        }
        case "cancelTimer" -> logged("cancel " + arguments[0], true);
        default -> throw new UnsupportedOperationException(method.getName());
    });
    private final RoutingContext routing = Fakes.fake(RoutingContext.class, (proxy, method, arguments) -> switch (method.getName()) {
        case "request" -> request;
        case "response" -> response;
        case "vertx" -> vertx;
        case "next" -> logged("next", null);
        default -> throw new UnsupportedOperationException(method.getName());
    });

    @Test
    void ENT_02_closesTheConnectionOfABodyThatIsNotWholeInTime() throws ReflectiveOperationException {
        bodyDeadline().getHandler().handle(routing);
        assertEquals(List.of("timer 250", "next"), events);
        Fakes.handle(expiry, TIMER);
        assertEquals(List.of("timer 250", "next", "close"), events);
    }

    @Test
    void ENT_02_stopsTheDeadlineWithTheBody() {
        bodyDeadline().getHandler().handle(routing);
        body.complete();
        assertEquals(List.of("timer 250", "next", "cancel 7"), events);
    }

    @Test
    void ENT_02_setsNoDeadlineForABodyAlreadyWhole() {
        ended = true;
        bodyDeadline().getHandler().handle(routing);
        assertEquals(List.of("next"), events);
    }

    @ParameterizedTest
    @CsvSource({",true", "0,true", "1000,true", "1001,false"})
    void ENT_01_letsThroughALengthUpToTheLimit(String length, boolean accepted) {
        declaredLength = length;
        oversizedBody().getHandler().handle(routing);
        assertEquals(accepted ? List.of("next") : List.of("resume", "413", "content-type: application/json",
                "{\"requestId\":\"<id>\",\"code\":\"TOO_LARGE\"}"), events);
    }

    @Test
    void ENT_01_S3_dropsARefusedBodyUpToABoundThenClosesOnce() throws ReflectiveOperationException {
        declaredLength = "1001";
        oversizedBody().getHandler().handle(routing);
        events.clear();
        read = OversizedBody.MAX_DROPPED_BYTES;
        Fakes.handle(chunks, null);
        assertEquals(List.of(), events);
        read++;
        Fakes.handle(chunks, null);
        assertEquals(List.of("close"), events);
        Fakes.handle(chunks, null);
        assertEquals(List.of("close"), events);
    }

    /** The bodies dropped have the same deadline as the others, and the server applies its own limit at order -2. */
    @Test
    void countsTheTimeOfABodyBeforeItsSizeAndBothBeforeTheServer() {
        assertTrue(bodyDeadline().getPriority() > oversizedBody().getPriority());
        assertTrue(oversizedBody().getPriority() > 2);
    }

    private static Filter bodyDeadline() {
        GatewayConfig.Admission admission = Fakes.fake(GatewayConfig.Admission.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "bodyTimeout" -> Duration.ofMillis(250);
            default -> throw new UnsupportedOperationException(method.getName());
        });
        GatewayConfig config = Fakes.fake(GatewayConfig.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "admission" -> admission;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        Filters filters = new Filters();
        new BodyDeadline(config).register(filters);
        return filters.getFilters().getFirst();
    }

    private static Filter oversizedBody() {
        MemorySize limit = new SmallRyeConfigBuilder().addDiscoveredConverters().withDefaultValue("limit", String.valueOf(LIMIT)).build()
                .getValue("limit", MemorySize.class);
        Filters filters = new Filters();
        new OversizedBody(limit).register(filters);
        return filters.getFilters().getFirst();
    }

    private Object logged(String event, Object result) {
        events.add(event);
        return result;
    }
}
