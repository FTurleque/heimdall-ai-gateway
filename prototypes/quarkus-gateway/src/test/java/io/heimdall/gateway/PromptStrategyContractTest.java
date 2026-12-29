package io.heimdall.gateway;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import java.text.MessageFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** PRS-03 and PRS-05 through the HTTP contract, with the base model of M1. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@Timeout(30)
class PromptStrategyContractTest {

    static final String SECRET_TEXT = "Le dossier SENTINELLE-42 contient trois faits.";

    @BeforeEach
    void reset() throws InterruptedException {
        FakeEngine.reset();
        awaitReadiness(200);
    }

    @Test
    void aRuntimeCarryingAnInstructionMakesTheBaseModelUnavailable() throws InterruptedException {
        FakeEngine.set("show", "{\"system\":\"Instruction synthétique intégrée.\"}");
        try {
            awaitReadiness(503);
            summarize().statusCode(503).body("code", equalTo("UNAVAILABLE"));
            assertEquals(0, FakeEngine.calls());
        } finally {
            FakeEngine.set("show", "{}");
            awaitReadiness(200);
        }
    }

    @Test
    void logsTheModelVersionAndStrategyWithoutContent() {
        List<String> lines = capture(() -> summarize().statusCode(200));
        String line = lines.stream().filter(entry -> entry.startsWith("summary ")).findFirst().orElseThrow();
        assertTrue(line.contains("profile=approved-model"), line);
        assertTrue(line.contains("version=base"), line);
        assertTrue(line.contains("strategy=INJECTED"), line);
        lines.forEach(entry -> {
            assertFalse(entry.contains("SENTINELLE"), entry);
            assertFalse(entry.contains("Tu résumes"), entry);
        });
    }

    static ValidatableResponse summarize() {
        return summarizeText(SECRET_TEXT);
    }

    static ValidatableResponse summarizeText(String text) {
        return given().header("Authorization", "Bearer test-token-argos-test-token-argos").contentType("application/json")
                .body(Map.of("text", text)).post("/v1/summaries").then();
    }

    /** The probe inspects the runtime again, so the answer follows the description the engine gives. */
    static void awaitReadiness(int status) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (given().get("/health/ready").statusCode() != status) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("readiness never became " + status);
            }
            Thread.sleep(20);
        }
    }

    /** Lines formatted as the log shows them, parameters included. */
    static List<String> capture(Runnable action) {
        List<String> lines = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord logRecord) {
                String message = logRecord.getMessage();
                Object[] parameters = logRecord.getParameters();
                if (parameters == null) {
                    lines.add(message);
                } else {
                    lines.add(message.contains("{0}") ? MessageFormat.format(message, parameters) : String.format(message, parameters));
                }
            }

            @Override
            public void flush() {
                // Records are kept in memory.
            }

            @Override
            public void close() {
                // Nothing to release.
            }
        };
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        try {
            action.run();
        } finally {
            root.removeHandler(handler);
        }
        return lines;
    }
}
