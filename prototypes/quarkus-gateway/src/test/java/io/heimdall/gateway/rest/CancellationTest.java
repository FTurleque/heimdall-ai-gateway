package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.vertx.core.AsyncResult;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Departures around the start of a request, which a real connection cannot place at will. */
class CancellationTest {

    private final List<Object> endHandlers = new ArrayList<>();

    @AfterEach
    void clearTheInterruption() {
        Thread.interrupted();
    }

    @Test
    void interruptsTheRequestOfAClientThatLeftBeforeItStarted() {
        try (Cancellation cancellation = new Cancellation(routing(true))) {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void interruptsTheRequestWhenItsClientLeaves() throws ReflectiveOperationException {
        try (Cancellation cancellation = new Cancellation(routing(false))) {
            assertFalse(Thread.interrupted());
            end(Future.failedFuture("closed"));
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void leavesAnAnsweredRequestAlone() throws ReflectiveOperationException {
        try (Cancellation cancellation = new Cancellation(routing(false))) {
            end(Future.succeededFuture());
            assertFalse(Thread.interrupted());
        }
    }

    @Test
    void leavesTheThreadAloneOnceTheRequestIsClosed() throws ReflectiveOperationException {
        new Cancellation(routing(false)).close();
        end(Future.failedFuture("closed"));
        assertFalse(Thread.interrupted());
    }

    private void end(AsyncResult<Void> outcome) throws ReflectiveOperationException {
        for (Object handler : endHandlers) {
            Handler.class.getMethod("handle", Object.class).invoke(handler, outcome);
        }
    }

    /** @param left whether the client left already: the end handlers added from then on never run */
    private RoutingContext routing(boolean left) {
        HttpServerResponse response = fake(HttpServerResponse.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "closed" -> left;
            default -> throw new UnsupportedOperationException(method.getName());
        });
        return fake(RoutingContext.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "response" -> response;
            case "addEndHandler" -> {
                endHandlers.add(arguments[0]);
                yield 0;
            }
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }

    private static <T> T fake(Class<T> type, InvocationHandler behaviour) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, behaviour));
    }
}
