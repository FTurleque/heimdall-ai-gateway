package io.heimdall.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The client against the real gateway, in front of the simulated engine. Runs on request, once
 * {@code node benchmarks/essai-application.mjs} serves (docs/benchmarks/essai-application.md).
 */
@Timeout(60)
@EnabledIfSystemProperty(named = "heimdall.essai", matches = "true", disabledReason = "needs benchmarks/essai-application.mjs")
class LiveGatewayTest {

    private static final URI GATEWAY = URI.create("http://127.0.0.1:18098");
    private static final URI ENGINE = URI.create("http://127.0.0.1:18099/_sim/config");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String TEXT = "Le dossier synthétique contient trois faits.";
    private static final GenerationRequest FICHE = GenerationRequest.ofText("fiche", TEXT).withInstruction("Résume ce texte.");
    private static final GenerationRequest COURTE = GenerationRequest.ofText("courte", TEXT).withInstruction("Résume ce texte.");

    private final HeimdallClient client = client("jeton-fictif-essai-jeton-fictif-essai");

    private static HeimdallClient client(String token) {
        return HeimdallClient.builder(token).address(GATEWAY).usageDeadline("courte", Duration.ofSeconds(2)).build();
    }

    @BeforeEach
    @AfterEach
    void heal() throws IOException, InterruptedException {
        engine("ok", 0);
    }

    private static void engine(String mode, int cutAfter) throws IOException, InterruptedException {
        String body = JSON.createObjectNode().put("mode", mode).put("coupe_apres", cutAfter).toString();
        try (HttpClient http = HttpClient.newHttpClient()) {
            assertEquals(200, http.send(HttpRequest.newBuilder(ENGINE).POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
        }
    }

    private static ErrorCode refusal(Executable call) {
        return assertThrows(HeimdallRefusal.class, call).code();
    }

    @Test
    void readsEveryOperation() throws IOException, InterruptedException {
        JsonNode schema = JSON.readTree("""
                {"type":"object","properties":{"resume":{"type":"string"}},"required":["resume"],"additionalProperties":false}""");
        assertEquals(new OperationStates(true, true, true), client.readiness());
        String summary = client.summarize(TEXT).text();
        assertTrue(client.summarize(TEXT, schema).output().get("resume").isTextual());
        TextAnswer generation = client.generate(FICHE);
        assertEquals(summary, generation.text());
        assertEquals(Optional.empty(), generation.profile());
        assertTrue(client.generate(FICHE, schema).output().get("resume").isTextual());
        List<String> fragments = new ArrayList<>();
        assertEquals(summary, client.stream(FICHE, fragments::add).text());
        assertEquals(summary, String.join("", fragments));
        assertTrue(fragments.size() > 1);
        assertTrue(client.metrics().requests().stream().anyMatch(count -> "essai".equals(count.client()) && "OK".equals(count.outcome())));
    }

    @Test
    void keepsTheSpaceOfItsIndex() throws InterruptedException {
        Vectors first = client.embed(List.of("Un.", "Deux."), ExpectedSpace.firstReading());
        Vectors again = client.embed(List.of("Un.", "Deux."), ExpectedSpace.known(first.signature().id()));
        assertArrayEquals(first.get(1), again.get(1));
        assertThrows(SpaceMismatch.class, () -> client.embed(List.of("Un."), ExpectedSpace.known("sha256:" + "0".repeat(64))));
    }

    @Test
    void readsTheRefusalsOfAnApplication() {
        assertEquals(ErrorCode.UNAUTHENTICATED, refusal(() -> client("jeton-fictif-inconnu-jeton-fictif-inconnu").summarize(TEXT)));
        assertEquals(ErrorCode.FORBIDDEN, refusal(() -> client("jeton-fictif-restreinte-jeton-fictif-restreinte").summarize(TEXT)));
        assertEquals(ErrorCode.FORBIDDEN, refusal(() -> client.generate(GenerationRequest.ofText("inconnu", TEXT).withInstruction("Résume."))));
        assertEquals(ErrorCode.INVALID_INPUT, refusal(() -> client.summarize("")));
        assertEquals(ErrorCode.TOO_LARGE, refusal(() -> client.summarize("a".repeat(300_000))));
    }

    /** The share of this application is one request an hour: the first may already be spent. */
    @Test
    void readsTheDelayOfASpentQuota() {
        HeimdallClient limited = client("jeton-fictif-quota-jeton-fictif-quota");
        HeimdallRefusal refusal = assertThrows(HeimdallRefusal.class, () -> {
            limited.summarize(TEXT);
            limited.summarize(TEXT);
        });
        assertEquals(ErrorCode.QUOTA_EXHAUSTED, refusal.code());
        assertTrue(refusal.retryAfter().orElseThrow().isPositive());
    }

    @ParameterizedTest
    @CsvSource({"erreur,UNAVAILABLE", "coupure,UNAVAILABLE", "malforme,BAD_RESPONSE", "blocage,TIMEOUT"})
    void readsTheFailuresOfTheEngine(String mode, ErrorCode expected) throws IOException, InterruptedException {
        engine(mode, 0);
        assertEquals(expected, refusal(() -> client.generate(COURTE)));
        assertEquals(expected, refusal(() -> client.stream(COURTE, fragment -> { })));
    }

    @Test
    void readsAStreamThatFailsAfterItsFirstFragments() throws IOException, InterruptedException {
        engine("ok", 2);
        List<String> fragments = new ArrayList<>();
        assertEquals(ErrorCode.UNAVAILABLE, refusal(() -> client.stream(FICHE, fragments::add)));
        assertEquals(2, fragments.size());
    }
}
