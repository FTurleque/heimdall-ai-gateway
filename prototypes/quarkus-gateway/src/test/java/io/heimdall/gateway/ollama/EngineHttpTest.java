package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Bounds and refusals of a call to the engine, whatever the operation. */
@Timeout(20)
class EngineHttpTest {

    private static final Duration ENOUGH = Duration.ofSeconds(5);
    private static final String PATH = "/essai";
    private static final Map<String, Object> BODY = Map.of("model", "local:7b");

    private ScriptedEngine engine;
    private EngineHttp http;

    @BeforeEach
    void start() throws IOException {
        engine = new ScriptedEngine("local:7b");
        http = new EngineHttp(engine.address(), new ObjectMapper());
    }

    @AfterEach
    void stop() {
        Thread.interrupted();
        engine.close();
    }

    @Test
    void acceptsAnAnswerOfExactlyTheBoundAndRefusesOneMoreByte() throws InterruptedException {
        engine.answer(PATH, "a".repeat(1_000));
        assertEquals(1_000, http.get(PATH, ENOUGH, 1_000).length);
        assertEquals(1_000, http.post(PATH, BODY, ENOUGH, 1_000).length);
        assertEquals(Code.BAD_RESPONSE, failure(() -> http.get(PATH, ENOUGH, 999)));
        assertEquals(Code.BAD_RESPONSE, failure(() -> http.post(PATH, BODY, ENOUGH, 999)));
    }

    /** A redirection counts as a failure: its target answers 200, and is never called. */
    @ParameterizedTest
    @ValueSource(ints = {201, 302, 307, 404, 500})
    void takesAnyStatusButSuccessForAnUnavailableEngine(int status) throws InterruptedException {
        engine.answer(PATH, status, "{}");
        assertEquals(Code.UNAVAILABLE, failure(() -> http.get(PATH, ENOUGH, 1_000)));
        assertEquals(Code.UNAVAILABLE, failure(() -> http.post(PATH, BODY, ENOUGH, 1_000)));
        assertEquals(Code.UNAVAILABLE, failure(() -> http.postForLines(PATH, BODY, ENOUGH, 1_000)));
        EngineHttp.Reply reply = http.postForReply(PATH, BODY, ENOUGH, 1_000);
        assertEquals(status + " {}", reply.status() + " " + new String(reply.body(), StandardCharsets.UTF_8));
        assertEquals(List.of(PATH, PATH, PATH, PATH), engine.paths());
    }

    @Test
    void endsACallAtItsDeadline() {
        engine.silence(PATH);
        Duration brief = Duration.ofMillis(100);
        assertEquals(Code.TIMEOUT, failure(() -> http.get(PATH, brief, 1_000)));
        assertEquals(Code.TIMEOUT, failure(() -> http.postForLines(PATH, BODY, brief, 1_000)));
    }

    /** A load gets its whole limit, which a count of nanoseconds may not hold. */
    @Test
    void waitsWithinAnExtremeDeadline() throws InterruptedException {
        engine.answer(PATH, "un\n");
        engine.silence("/muet");
        Duration extreme = Duration.ofDays(200_000);
        assertEquals(3, http.post(PATH, BODY, extreme, 1_000).length);
        try (EngineLines lines = http.postForLines(PATH, BODY, extreme, 1_000)) {
            assertEquals("un", lines.next(extreme));
        }
        assertEquals(Code.TIMEOUT, failure(() -> http.get("/muet", extreme.negated(), 1_000)));
    }

    @Test
    void takesAnEngineOutOfReachForAnUnavailableOne() {
        EngineHttp nowhere = new EngineHttp(URI.create("http://127.0.0.1:1"), new ObjectMapper());
        assertEquals(Code.UNAVAILABLE, failure(() -> nowhere.get(PATH, ENOUGH, 1_000)));
        assertEquals(Code.UNAVAILABLE, failure(() -> nowhere.postForLines(PATH, BODY, ENOUGH, 1_000)));
    }

    @Test
    void sendsNothingForACallerWhoAlreadyLeft() {
        engine.answer(PATH, "{}");
        for (Executable call : List.<Executable>of(() -> http.get(PATH, ENOUGH, 1_000), () -> http.postForLines(PATH, BODY, ENOUGH, 1_000))) {
            Thread.currentThread().interrupt();
            assertThrows(InterruptedException.class, call);
            assertFalse(Thread.interrupted(), "the exception carries the departure");
        }
        assertEquals(List.of(), engine.paths());
    }

    @Test
    void readsLinesUpToTheBoundOfTheWholeAnswer() throws InterruptedException {
        engine.answer(PATH, "un\ndeux\n");
        try (EngineLines lines = http.postForLines(PATH, BODY, ENOUGH, 8)) {
            assertEquals("un", lines.next(ENOUGH));
            assertEquals("deux", lines.next(ENOUGH));
            assertNull(lines.next(ENOUGH));
        }
        assertEquals("{\"model\":\"local:7b\"}", engine.lastBody(PATH));
        try (EngineLines lines = http.postForLines(PATH, BODY, ENOUGH, 7)) {
            assertEquals(Code.BAD_RESPONSE, failure(() -> {
                while (lines.next(ENOUGH) != null) {
                    // The lines below the bound may precede the refusal.
                }
            }));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"?", "{", "{} {}", "{}]"})
    void refusesAnythingButOneJsonValue(String body) {
        assertEquals(Code.BAD_RESPONSE, failure(() -> http.tree(body.getBytes(StandardCharsets.UTF_8))));
    }

    private static Code failure(Executable call) {
        return assertThrows(GatewayFailure.class, call).code();
    }
}
