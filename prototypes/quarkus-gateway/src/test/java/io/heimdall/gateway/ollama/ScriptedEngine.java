package io.heimdall.gateway.ollama;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.heimdall.gateway.TestProfiles;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Engine on loopback whose answers a test writes path by path, and that keeps the calls it receives. No model is involved. */
final class ScriptedEngine implements AutoCloseable {

    /** Call received, with its body. */
    record Call(String path, String body) {
    }

    private record Answer(int status, String body) {
    }

    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private final List<Call> calls = new CopyOnWriteArrayList<>();
    private final CountDownLatch over = new CountDownLatch(1);
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final HttpServer server;

    /** Starts an engine whose cloud is disabled and that holds {@code model}, in its store and in its memory. */
    ScriptedEngine(String model) throws IOException {
        answer("/api/status", "{\"cloud\":{\"disabled\":true}}");
        answer("/api/tags", "{\"models\":[{\"name\":\"" + model + "\",\"digest\":\"" + TestProfiles.DIGEST + "\"}]}");
        answer("/api/version", "{\"version\":\"0.32.0\"}");
        answer("/api/ps", "{\"models\":[{\"name\":\"" + model + "\"}]}");
        answer("/api/show", "{}");
        answer("/api/generate", "{\"done\":true}");
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(threads);
        server.createContext("/", this::serve);
        server.start();
    }

    URI address() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    void answer(String path, String body) {
        answer(path, 200, body);
    }

    void answer(String path, int status, String body) {
        answers.put(path, new Answer(status, body));
    }

    /** Leaves the calls to a path without an answer until the engine closes. */
    void silence(String path) {
        answers.remove(path);
    }

    /** Paths called, in their order. */
    List<String> paths() {
        return calls.stream().map(Call::path).toList();
    }

    /** Body of the last call to a path. */
    String lastBody(String path) {
        return calls.stream().filter(call -> call.path().equals(path)).reduce((first, last) -> last).orElseThrow().body();
    }

    void forget() {
        calls.clear();
    }

    private void serve(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        calls.add(new Call(path, new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
        Answer answer = answers.get(path);
        try (exchange) {
            if (answer == null) {
                over.await();
                return;
            }
            byte[] body = answer.body().getBytes(StandardCharsets.UTF_8);
            // A redirection to a path that would succeed: following it would show.
            exchange.getResponseHeaders().set("Location", "/api/status");
            exchange.sendResponseHeaders(answer.status(), body.length);
            exchange.getResponseBody().write(body);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        over.countDown();
        server.stop(0);
        threads.close();
    }
}
