package io.heimdall.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

/** HTTP/1.1 client that asks a generation for events and reads them one by one. Every wait is bounded. */
final class SseClient {

    static final String EVENT_STREAM = "text/event-stream";

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration PATIENCE = Duration.ofSeconds(15);

    /** One event: its name and its JSON data. */
    record Event(String name, JsonNode data) {
    }

    /**
     * Whole answer to a request for events: the events of a stream, or the body of an ordinary answer.
     *
     * @param profile {@code Heimdall-Profile} header, empty without it
     */
    record Reply(int status, String contentType, String profile, String body) {

        List<Event> events() {
            List<Event> events = new ArrayList<>();
            Iterator<String> lines = body.lines().iterator();
            for (Event event = next(lines); event != null; event = next(lines)) {
                events.add(event);
            }
            return events;
        }

        List<String> names() {
            return events().stream().map(Event::name).toList();
        }

        /** Texts of the fragments, in the order received. */
        List<String> fragments() {
            return events().stream().filter(event -> "fragment".equals(event.name())).map(event -> event.data().path("text").asText()).toList();
        }

        Event last() {
            return events().getLast();
        }

        JsonNode json() {
            return tree(body);
        }
    }

    /** Stream left open: the test reads its events as they come. */
    static final class Open implements AutoCloseable {
        private final HttpClient client;
        private final Stream<String> body;
        private final Iterator<String> lines;

        private Open(HttpClient client, Stream<String> body) {
            this.client = client;
            this.body = body;
            this.lines = body.iterator();
        }

        /** Next event, or {@code null} once the server closed the stream. */
        Event next() {
            return SseClient.next(lines);
        }

        @Override
        public void close() {
            body.close();
            client.shutdownNow();
        }
    }

    private SseClient() {
    }

    /** Sends the request and reads the answer until the server ends it. */
    static Reply post(URI endpoint, String token, String body) {
        try (HttpClient client = client()) {
            HttpResponse<String> response = await(client, request(endpoint, token, body), HttpResponse.BodyHandlers.ofString());
            return new Reply(response.statusCode(), response.headers().firstValue("Content-Type").orElse(""),
                    response.headers().firstValue("Heimdall-Profile").orElse(""), response.body());
        }
    }

    /** Sends the request and returns once the server answered 200 with events. */
    static Open open(URI endpoint, String token, String body) {
        HttpClient client = client();
        HttpResponse<Stream<String>> response = await(client, request(endpoint, token, body), HttpResponse.BodyHandlers.ofLines());
        if (response.statusCode() != 200) {
            client.shutdownNow();
            throw new AssertionError("no stream: status " + response.statusCode());
        }
        return new Open(client, response.body());
    }

    /** Without a version, this client would ask the server to upgrade a clear connection to HTTP/2. */
    private static HttpClient client() {
        return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    private static HttpRequest request(URI endpoint, String token, String body) {
        return HttpRequest.newBuilder(endpoint).header("Content-Type", "application/json").header("Accept", EVENT_STREAM)
                .header("Authorization", "Bearer " + token).POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private static <T> HttpResponse<T> await(HttpClient client, HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        try {
            return client.sendAsync(request, handler).get(PATIENCE.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting for the answer", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AssertionError("no answer within " + PATIENCE, e);
        }
    }

    /** Reads the lines of one event, up to the blank line that ends it. */
    private static Event next(Iterator<String> lines) {
        String name = null;
        StringBuilder data = new StringBuilder();
        while (lines.hasNext()) {
            String line = lines.next();
            if (line.isEmpty()) {
                if (name != null || !data.isEmpty()) {
                    return new Event(name, tree(data.toString()));
                }
            } else if (line.startsWith("event:")) {
                name = line.substring("event:".length()).strip();
            } else if (line.startsWith("data:")) {
                data.append(line.substring("data:".length()).strip());
            }
        }
        return null;
    }

    private static JsonNode tree(String content) {
        try {
            return JSON.readTree(content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
