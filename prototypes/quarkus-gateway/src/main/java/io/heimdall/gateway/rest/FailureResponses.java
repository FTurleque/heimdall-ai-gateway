package io.heimdall.gateway.rest;

import io.heimdall.gateway.domain.GatewayFailure.Code;
import jakarta.ws.rs.NotSupportedException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/** Error body of the contract, including for requests rejected before they reach a resource. */
public class FailureResponses {

    @ServerExceptionMapper
    Response unsupportedMedia(NotSupportedException ignored) {
        return of(Code.UNSUPPORTED_MEDIA, UUID.randomUUID());
    }

    static Response of(Code code, UUID requestId) {
        return of(code, requestId, OptionalInt.empty());
    }

    /** The position of the text at fault joins the body when the failure designates one. */
    static Response of(Code code, UUID requestId, OptionalInt textIndex) {
        int status = switch (code) {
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
        body.put("code", code);
        textIndex.ifPresent(index -> body.put("textIndex", index));
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
