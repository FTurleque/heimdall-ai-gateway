package io.heimdall.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Local engine whose behaviour is chosen by each test. No model is involved.
 *
 * <p>Its state lives in system properties: Quarkus loads this class in two class loaders.
 */
public class FakeEngine implements QuarkusTestResourceLifecycleManager {

    static final String COMPLETE = "{\"message\":{\"content\":\"Trois faits conservés.\"},\"done\":true,\"done_reason\":\"stop\"}";
    private static final String MODELS = "{\"models\":[{\"name\":\"other\"},{\"name\":\"approved-model\"}]}";

    private HttpServer server;

    static void reset() {
        set("calls", "0");
        set("status", "200");
        set("answer", COMPLETE);
        set("delay", "0");
        set("models", MODELS);
        set("body", "");
    }

    static void set(String name, String value) {
        System.setProperty("fake-engine." + name, value);
    }

    static String get(String name) {
        return System.getProperty("fake-engine." + name);
    }

    static int calls() {
        return Integer.parseInt(get("calls"));
    }

    @Override
    public Map<String, String> start() {
        reset();
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/api/tags", exchange -> answer(exchange, get("models")));
        server.createContext("/api/chat", exchange -> {
            synchronized (FakeEngine.class) {
                set("calls", String.valueOf(calls() + 1));
            }
            set("body", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(Long.parseLong(get("delay")));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            answer(exchange, get("answer"));
        });
        server.start();
        return Map.of("heimdall.engine.url", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    private static void answer(HttpExchange exchange, String content) throws IOException {
        byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(Integer.parseInt(get("status")), body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    @Override
    public void stop() {
        server.stop(0);
    }
}
