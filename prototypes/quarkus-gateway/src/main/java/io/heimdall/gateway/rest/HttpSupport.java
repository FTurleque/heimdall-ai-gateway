package io.heimdall.gateway.rest;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.IOException;
import java.time.Duration;
import java.util.Locale;
import org.jboss.logging.Logger;

/** Reading of the shared parts of a request and of its timing header. */
final class HttpSupport {

    /** Status of a request the client abandoned. */
    static final int CLIENT_CLOSED_REQUEST = 499;

    private static final Logger LOG = Logger.getLogger(HttpSupport.class);
    private static final String BEARER = "Bearer ";

    private HttpSupport() {
    }

    /** Token of an {@code Authorization} header, or {@code null} when it holds none. */
    static String bearer(String authorization) {
        return authorization != null && authorization.startsWith(BEARER) ? authorization.substring(BEARER.length()) : null;
    }

    /**
     * Reads a body that holds one JSON object and nothing else.
     *
     * @throws GatewayFailure TOO_LARGE above {@code maxBytes}, INVALID_INPUT for any other content
     */
    static JsonNode jsonObject(ObjectMapper json, byte[] body, int maxBytes) {
        if (body.length > maxBytes) {
            throw new GatewayFailure(Code.TOO_LARGE);
        }
        try {
            JsonNode root = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
            if (root != null && root.isObject()) {
                return root;
            }
        } catch (IOException e) {
            // The cause is left out: its message quotes the body.
            LOG.debug("Unreadable JSON body");
        }
        throw new GatewayFailure(Code.INVALID_INPUT);
    }

    /** Value of the {@code Server-Timing} header for the two phases of a request. */
    static String serverTiming(Duration queued, Duration engine) {
        return "queue;dur=" + millis(queued) + ", engine;dur=" + millis(engine);
    }

    private static String millis(Duration duration) {
        return String.format(Locale.ROOT, "%.3f", duration.toNanos() / 1_000_000.0);
    }
}
