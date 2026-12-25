package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import jakarta.ws.rs.NotSupportedException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/** Error body of the contract, including for requests rejected before they reach a resource. */
public class FailureResponses {

    @ServerExceptionMapper
    Response unsupportedMedia(NotSupportedException ignored) {
        return of(new GatewayFailure(Code.UNSUPPORTED_MEDIA), UUID.randomUUID());
    }

    /**
     * The position of the text at fault joins the body when the failure designates one, and the seconds left before the
     * hour of the application ends go in {@code Retry-After} when it knows them.
     */
    static Response of(GatewayFailure failure, UUID requestId) {
        int status = switch (failure.code()) {
            case INVALID_INPUT -> 400;
            case UNAUTHENTICATED -> 401;
            case FORBIDDEN -> 403;
            case TOO_LARGE -> 413;
            case UNSUPPORTED_MEDIA -> 415;
            case CONTEXT_LIMIT -> 422;
            case QUOTA_EXHAUSTED, BUSY -> 429;
            case BAD_RESPONSE -> 502;
            case UNAVAILABLE -> 503;
            case TIMEOUT -> 504;
        };
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("requestId", requestId);
        body.put("code", failure.code());
        failure.textIndex().ifPresent(index -> body.put("textIndex", index));
        Response.ResponseBuilder response = Response.status(status).type(MediaType.APPLICATION_JSON).entity(body);
        failure.retryAfterSeconds().ifPresent(seconds -> response.header(HttpHeaders.RETRY_AFTER, seconds));
        return response.build();
    }
}
