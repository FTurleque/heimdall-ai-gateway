package io.heimdall.gateway.rest;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/** Parts of a server that a test drives by hand. A method the test does not expect fails. */
final class Fakes {

    private Fakes() {
    }

    static <T> T fake(Class<T> type, InvocationHandler behaviour) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, behaviour));
    }

    /** Request whose connection stays open. */
    static RoutingContext openConnection() {
        return openConnection(new HashMap<>());
    }

    /** @param headers receives the headers put on the response */
    static RoutingContext openConnection(Map<String, String> headers) {
        HttpServerResponse response = fake(HttpServerResponse.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "closed" -> false;
            case "putHeader" -> {
                headers.put(arguments[0].toString(), arguments[1].toString());
                yield proxy;
            }
            default -> throw new UnsupportedOperationException(method.getName());
        });
        return fake(RoutingContext.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "response" -> response;
            case "addEndHandler" -> 0;
            default -> throw new UnsupportedOperationException(method.getName());
        });
    }

    /** Hands an event to a handler that the code under test registered. */
    static void handle(Object handler, Object event) throws ReflectiveOperationException {
        Handler.class.getMethod("handle", Object.class).invoke(handler, event);
    }
}
