package io.heimdall.gateway.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import jakarta.ws.rs.NotSupportedException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Status and body of each refusal, as the contract publishes them. */
class FailureResponsesTest {

    private static final UUID ID = UUID.randomUUID();

    @ParameterizedTest
    @CsvSource({"INVALID_INPUT,400", "UNAUTHENTICATED,401", "FORBIDDEN,403", "TOO_LARGE,413", "UNSUPPORTED_MEDIA,415", "CONTEXT_LIMIT,422",
        "QUOTA_EXHAUSTED,429", "BUSY,429", "BAD_RESPONSE,502", "UNAVAILABLE,503", "TIMEOUT,504"})
    void givesEachCodeItsStatus(Code code, int status) {
        Response response = FailureResponses.of(new GatewayFailure(code), ID);
        assertEquals(status, response.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_TYPE, response.getMediaType());
        assertEquals(Map.of("requestId", ID, "code", code), response.getEntity());
        assertNull(response.getHeaderString("Retry-After"));
    }

    @Test
    void designatesTheTextAtFaultAndTheWaitOnlyWhenTheFailureKnowsThem() {
        assertEquals(Map.of("requestId", ID, "code", Code.CONTEXT_LIMIT, "textIndex", 0),
                FailureResponses.of(new GatewayFailure(Code.CONTEXT_LIMIT, 0), ID).getEntity());
        assertEquals("30", FailureResponses.of(GatewayFailure.quotaExhausted(30), ID).getHeaderString("Retry-After"));
    }

    @Test
    void refusesAnotherMediaWithTheBodyOfTheContract() {
        Response response = new FailureResponses().unsupportedMedia(new NotSupportedException());
        assertEquals(415, response.getStatus());
        Map<?, ?> body = assertInstanceOf(Map.class, response.getEntity());
        assertEquals(Code.UNSUPPORTED_MEDIA, body.get("code"));
        assertInstanceOf(UUID.class, body.get("requestId"));
    }
}
