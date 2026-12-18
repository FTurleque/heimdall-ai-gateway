package io.heimdall.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.application.ModelKeeper;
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
    static final String LOADED = "{\"models\":[{\"name\":\"other\"},{\"name\":\"approved-model\"}]}";
    static final String CLOUD_DISABLED = "{\"cloud\":{\"disabled\":true,\"source\":\"env\"}}";

    private HttpServer server;

    static void reset() {
        set("calls", "0");
        set("loads", "0");
        set("status", "200");
        set("answer", COMPLETE);
        set("delay", "0");
        set("loaded", LOADED);
        set("cloud", CLOUD_DISABLED);
        set("body", "");
        set("load", "");
        set("show", "{}");
    }

    static void set(String name, String value) {
        System.setProperty("fake-engine." + name, value);
    }

    static String get(String name) {
        return System.getProperty("fake-engine." + name);
    }

    /** Inference calls of requests received; loads, probes and the warm-up are not counted. */
    static int calls() {
        return Integer.parseInt(get("calls"));
    }

    static int loads() {
        return Integer.parseInt(get("loads"));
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
        server.createContext("/api/status", exchange -> answer(exchange, "200", get("cloud")));
        server.createContext("/api/ps", exchange -> answer(exchange, "200", get("loaded")));
        server.createContext("/api/show", exchange -> answer(exchange, "200", get("show")));
        server.createContext("/api/generate", exchange -> {
            set("load", read(exchange));
            increment("loads");
            answer(exchange, "200", "{\"done\":true,\"done_reason\":\"load\"}");
        });
        server.createContext("/api/chat", exchange -> {
            String request = read(exchange);
            // Answered at once and apart: the warm-up happens once, whatever the behaviour a test asks for.
            if (request.contains(ModelKeeper.WARM_UP_TEXT)) {
                answer(exchange, "200", COMPLETE);
                return;
            }
            increment("calls");
            set("body", request);
            try {
                Thread.sleep(Long.parseLong(get("delay")));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            answer(exchange, get("status"), get("answer"));
        });
        server.start();
        return Map.of("heimdall.engine.url", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    private static synchronized void increment(String name) {
        set(name, String.valueOf(Integer.parseInt(get(name)) + 1));
    }

    private static String read(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void answer(HttpExchange exchange, String status, String content) throws IOException {
        byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(Integer.parseInt(status), body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    @Override
    public void stop() {
        server.stop(0);
    }
}
