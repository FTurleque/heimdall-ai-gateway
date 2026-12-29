package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Last configuration of a replacement, through the HTTP contract: the next token of {@code argos} became its token and
 * the former one is gone. The configuration that precedes it, with both tokens, is the common one of the tests:
 * {@link RequestLogTest} serves each of them.
 */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(TokenRotationContractTest.Replaced.class)
@Timeout(30)
class TokenRotationContractTest {

    /** Token of the common configuration of the tests, declared nowhere in this one. */
    private static final String FORMER = "test-token-argos-test-token-argos";
    private static final String KEPT = "test-token-argos-next-test-token-argos-next";
    private static final String CURRENT_MARKED = "SENTINELLE-COURANT-SENTINELLE-CO";
    private static final String NEXT_MARKED = "SENTINELLE-SUIVANT-SENTINELLE-SU";

    /** Both marked tokens have the least length (JET-05). */
    private static final int LEAST = 32;

    /** The former token gives way to the next one; another application holds two marked tokens. */
    public static class Replaced implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            // The common configuration declares a next token that an override cannot remove: another value replaces it.
            return Map.of("heimdall.clients.argos.token", KEPT, "heimdall.clients.argos.next-token", "test-token-argos-later-test-token-argos-later",
                    "heimdall.clients.marquee.token", CURRENT_MARKED, "heimdall.clients.marquee.next-token", NEXT_MARKED,
                    "heimdall.clients.marquee.operations", "summary");
        }
    }

    @BeforeEach
    void reset() throws InterruptedException {
        PromptStrategyContractTest.awaitReadiness(200);
        FakeEngine.reset();
    }

    @Test
    void JET_02_S1_refusesTheFormerTokenWithoutInference() {
        summarize(FORMER).statusCode(401).body("code", equalTo("UNAUTHENTICATED"));
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void JET_02_S2_servesTheKeptToken() {
        summarize(KEPT).statusCode(200);
        assertEquals(1, FakeEngine.calls());
    }

    @Test
    void JET_05_S2_servesTokensOfTheLeastLength() {
        for (String token : List.of(CURRENT_MARKED, NEXT_MARKED)) {
            assertEquals(LEAST, token.length());
            summarize(token).statusCode(200);
        }
    }

    @Test
    void T06_writesNoTokenInTheLog() {
        List<String> lines = PromptStrategyContractTest.capture(() -> {
            summarize(CURRENT_MARKED).statusCode(200);
            summarize(NEXT_MARKED).statusCode(200);
            summarize("SENTINELLE-INCONNU-SENTINELLE-INCONNU").statusCode(401);
            vectorize(CURRENT_MARKED).statusCode(403);
            vectorize(NEXT_MARKED).statusCode(403);
        });
        String log = String.join("\n", lines);
        for (String expected : List.of("summary client=marquee token=current ", "summary client=marquee token=next ",
                "summary client=unknown profile=", "vectors client=marquee token=current outcome=FORBIDDEN",
                "vectors client=marquee token=next outcome=FORBIDDEN")) {
            assertTrue(log.contains(expected), log);
        }
        assertFalse(log.contains("SENTINELLE"), log);
    }

    private static ValidatableResponse summarize(String token) {
        return post("/v1/summaries", token, "{\"text\":\"a\"}");
    }

    private static ValidatableResponse vectorize(String token) {
        return post("/v1/vectors", token, "{\"texts\":[\"a\"]}");
    }

    private static ValidatableResponse post(String path, String token, String body) {
        return given().auth().oauth2(token).contentType("application/json").body(body).post(path).then();
    }
}
