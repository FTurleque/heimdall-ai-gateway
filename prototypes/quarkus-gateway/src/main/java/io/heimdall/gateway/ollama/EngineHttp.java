package io.heimdall.gateway.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Bounded calls to the engine. Never follows redirects, uses a proxy or retries. */
final class EngineHttp {

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);

    /** Status and body of an answer of the engine. */
    record Reply(int status, byte[] body) {
    }

    private final URI engine;
    private final ObjectMapper json;
    private final HttpClient client;

    EngineHttp(URI engine, ObjectMapper json) {
        this.engine = engine;
        this.json = json;
        this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER).proxy(HttpClient.Builder.NO_PROXY).build();
    }

    /** Answer body of a call that succeeded; any other status is UNAVAILABLE. */
    byte[] get(String path, Duration remaining, int maxBytes) throws InterruptedException {
        return success(exchange(HttpRequest.newBuilder(engine.resolve(path)).GET().build(), remaining, maxBytes));
    }

    /** Answer body of a call that succeeded; any other status is UNAVAILABLE. */
    byte[] post(String path, Map<String, Object> body, Duration remaining, int maxBytes) throws InterruptedException {
        return success(postForReply(path, body, remaining, maxBytes));
    }

    /** Status and body of a call, whatever the status. */
    Reply postForReply(String path, Map<String, Object> body, Duration remaining, int maxBytes) throws InterruptedException {
        return exchange(postRequest(path, body), remaining, maxBytes);
    }

    /**
     * Opens a call whose answer comes line by line, and returns once the engine sent its status. The caller reads the
     * lines within its own deadline and closes them.
     *
     * @param maxBytes bound of the whole answer
     * @throws GatewayFailure UNAVAILABLE for any status but 200 or an engine out of reach, TIMEOUT when no status comes
     *         in time
     */
    EngineLines postForLines(String path, Map<String, Object> body, Duration remaining, int maxBytes) throws InterruptedException {
        HttpRequest request = postRequest(path, body);
        // A call sent then aborted can still reach the engine: a caller who already left sends nothing.
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        EngineLines lines = new EngineLines(maxBytes);
        CompletableFuture<HttpResponse<Void>> exchange = client.sendAsync(request, info -> lines);
        boolean open = false;
        try {
            if (exchange.get(TimeUnit.NANOSECONDS.convert(remaining), TimeUnit.NANOSECONDS).statusCode() != 200) {
                throw new GatewayFailure(Code.UNAVAILABLE);
            }
            open = true;
            return lines;
        } catch (ExecutionException e) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        } catch (TimeoutException e) {
            throw new GatewayFailure(Code.TIMEOUT);
        } finally {
            if (!open) {
                lines.close();
                exchange.cancel(true);
            }
        }
    }

    private HttpRequest postRequest(String path, Map<String, Object> body) {
        try {
            return HttpRequest.newBuilder(engine.resolve(path)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build();
        } catch (JsonProcessingException e) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
    }

    JsonNode tree(byte[] body) {
        try {
            return json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
        } catch (IOException e) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
    }

    private static byte[] success(Reply reply) {
        if (reply.status() != 200) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
        return reply.body();
    }

    private Reply exchange(HttpRequest request, Duration remaining, int maxBytes) throws InterruptedException {
        // A call sent then aborted can still reach the engine: a caller who already left sends nothing.
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        CompletableFuture<HttpResponse<byte[]>> exchange =
                client.sendAsync(request, info -> new BoundedBody(maxBytes));
        try {
            HttpResponse<byte[]> response = exchange.get(TimeUnit.NANOSECONDS.convert(remaining), TimeUnit.NANOSECONDS);
            return new Reply(response.statusCode(), response.body());
        } catch (ExecutionException e) {
            throw new GatewayFailure(tooLarge(e) ? Code.BAD_RESPONSE : Code.UNAVAILABLE);
        } catch (TimeoutException e) {
            throw new GatewayFailure(Code.TIMEOUT);
        } finally {
            // Aborts the transport on timeout or interruption; no effect once completed.
            exchange.cancel(true);
        }
    }

    private static boolean tooLarge(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (BoundedBody.TOO_LARGE.equals(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }
}
