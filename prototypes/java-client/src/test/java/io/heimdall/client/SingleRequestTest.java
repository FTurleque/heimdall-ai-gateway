package io.heimdall.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.ThrowingConsumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * One call sends one request, whatever becomes of it, and a refusal is told from an unknown outcome. The JVM of the tests
 * runs with {@code jdk.httpclient.enableAllMethodRetry}, under which the JDK sends any request again by itself.
 */
@Timeout(60)
class SingleRequestTest {

    private static final String SUMMARY = "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"summary\":\"Texte.\"}";
    private static final GenerationRequest GENERATION = GenerationRequest.ofText("fiche", "Bonjour.");

    private TrialGateway gateway;

    @BeforeEach
    void start() throws IOException {
        gateway = new TrialGateway();
    }

    @AfterEach
    void stop() throws IOException {
        gateway.close();
    }

    static Stream<ThrowingConsumer<HeimdallClient>> everyOperation() {
        return Stream.of(client -> client.summarize("Bonjour."), client -> client.generate(GENERATION),
                client -> client.stream(GENERATION, fragment -> { }), HeimdallClient::metrics, HeimdallClient::readiness,
                client -> client.embed(List.of("Bonjour."), ExpectedSpace.firstReading()));
    }

    @Test
    void theJvmOfTheTestsAllowsTheJdkToRepeat() {
        assertEquals("true", System.getProperty("jdk.httpclient.enableAllMethodRetry"));
    }

    @Test
    void REL_03_S2_handsOverAQuotaRefusalWithItsDelay() throws InterruptedException {
        gateway.then(TrialGateway.json(429, failure("QUOTA_EXHAUSTED"), "Retry-After: 1800"));
        HeimdallRefusal refusal = assertThrows(HeimdallRefusal.class, () -> gateway.client().build().summarize("Bonjour."));
        assertEquals(ErrorCode.QUOTA_EXHAUSTED, refusal.code());
        assertEquals(Optional.of(Duration.ofMinutes(30)), refusal.retryAfter());
        assertEquals(1, gateway.requests().size());
    }

    @ParameterizedTest
    @CsvSource({"QUOTA_EXHAUSTED,3600,3600", "QUOTA_EXHAUSTED,1,1", "QUOTA_EXHAUSTED,3601,", "QUOTA_EXHAUSTED,0,", "QUOTA_EXHAUSTED,-5,",
            "QUOTA_EXHAUSTED,bientôt,", "QUOTA_EXHAUSTED,99999999999,", "BUSY,60,"})
    void readsOnlyADelayTheContractAllows(String code, String header, Integer seconds) {
        gateway.then(TrialGateway.json(429, failure(code), "Retry-After: " + header));
        HeimdallRefusal refusal = assertThrows(HeimdallRefusal.class, () -> gateway.client().build().summarize("Bonjour."));
        assertEquals(Optional.ofNullable(seconds).map(Duration::ofSeconds), refusal.retryAfter());
    }

    @ParameterizedTest
    @MethodSource("everyOperation")
    void REL_03_S3_saysTheOutcomeUnknownWhenTheConnectionClosesWithoutAnAnswer(ThrowingConsumer<HeimdallClient> operation) {
        gateway.then(TrialGateway.DROP).then(TrialGateway.json(200, SUMMARY));
        assertThrows(UnknownOutcome.class, () -> operation.accept(gateway.client().build()));
        assertEquals(1, gateway.requests().size());
    }

    /** The connection of the first call stays open: a client that kept it would be given to the second, and repeat it. */
    @ParameterizedTest
    @MethodSource("everyOperation")
    void doesNotRepeatAfterAServedRequest(ThrowingConsumer<HeimdallClient> operation) throws InterruptedException {
        gateway.then(TrialGateway.json(200, SUMMARY)).then(TrialGateway.DROP).then(TrialGateway.json(200, SUMMARY));
        HeimdallClient client = gateway.client().build();
        assertEquals("Texte.", client.summarize("Bonjour.").text());
        assertThrows(UnknownOutcome.class, () -> operation.accept(client));
        assertEquals(2, gateway.requests().size());
    }

    @Test
    void saysTheOutcomeUnknownWhenTheBodyBreaks() {
        gateway.then(TrialGateway.raw(TrialGateway.head(200, "application/json") + "Content-Length: 500\r\n\r\n{\"requestId\":"));
        assertThrows(UnknownOutcome.class, () -> gateway.client().build().summarize("Bonjour."));
        assertEquals(1, gateway.requests().size());
    }

    @Test
    void waitsForTheDeadlineAndTheMarginThenLeaves() throws InterruptedException {
        for (String start : List.of("", TrialGateway.head(200, "application/json") + "Content-Length: 500\r\n\r\n{")) {
            gateway.then(gateway.silence(start));
            HeimdallClient client = gateway.client().deadline(Duration.ofMillis(1200)).margin(Duration.ofMillis(300)).build();
            long start1 = System.nanoTime();
            UnknownOutcome outcome = assertThrows(UnknownOutcome.class, () -> client.summarize("Bonjour."));
            assertTrue(System.nanoTime() - start1 >= Duration.ofMillis(1500).toNanos(), "left before the deadline and the margin");
            assertEquals(UnknownOutcome.LATE, outcome.getMessage());
        }
        assertEquals(2, gateway.requests().size());
        gateway.awaitDeparture();
    }

    @Test
    void appliesTheDeadlineOfTheUsage() {
        gateway.then(gateway.silence("")).then(gateway.silence(""));
        HeimdallClient client = gateway.client().deadline(Duration.ofHours(1)).usageDeadline("fiche", Duration.ofSeconds(1))
                .margin(Duration.ofMillis(50)).build();
        assertThrows(UnknownOutcome.class, () -> client.generate(GENERATION));
        assertThrows(UnknownOutcome.class, () -> client.stream(GENERATION, fragment -> { }));
        assertEquals(2, gateway.requests().size());
    }

    @Test
    void sendsNothingWhenTheGatewayIsAbsent() throws IOException {
        URI nobody;
        try (ServerSocket closed = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            nobody = URI.create("http://127.0.0.1:" + closed.getLocalPort());
        }
        assertThrows(GatewayUnreachable.class, () -> gateway.client().address(nobody).build().summarize("Bonjour."));
    }

    /** The JDK then tries to connect again: that failure does not mean that nothing left. */
    @ParameterizedTest
    @MethodSource("everyOperation")
    void saysTheOutcomeUnknownWhenTheGatewayStopsAfterTheRequest(ThrowingConsumer<HeimdallClient> operation) {
        gateway.then(out -> {
            gateway.stopListening();
            return false;
        });
        assertThrows(UnknownOutcome.class, () -> operation.accept(gateway.client().build()));
        assertEquals(1, gateway.requests().size());
    }

    @Test
    void closesTheConnectionOfAnInterruptedCaller() throws InterruptedException {
        gateway.then(gateway.silence(""));
        HeimdallClient client = gateway.client().build();
        AtomicReference<Throwable> end = new AtomicReference<>();
        Thread caller = Thread.ofVirtual().start(() -> {
            try {
                client.summarize("Bonjour.");
            } catch (InterruptedException | RuntimeException e) {
                end.set(e);
            }
        });
        gateway.awaitRequest();
        caller.interrupt();
        caller.join();
        assertInstanceOf(InterruptedException.class, end.get());
        gateway.awaitDeparture();
        assertEquals(1, gateway.requests().size());
    }

    @Test
    void sendsNothingForACallerAlreadyInterrupted() {
        HeimdallClient client = gateway.client().build();
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> client.summarize("Bonjour."));
        assertEquals(List.of(), gateway.requests());
    }

    /** The token would leave with the request to an address the application did not choose. */
    @Test
    void doesNotFollowARedirection() throws IOException {
        try (TrialGateway elsewhere = new TrialGateway().then(TrialGateway.json(200, SUMMARY))) {
            gateway.then(TrialGateway.json(307, "", "Location: " + elsewhere.address() + "/v1/summaries"));
            UnexpectedAnswer answer = assertThrows(UnexpectedAnswer.class, () -> gateway.client().build().summarize("Bonjour."));
            assertEquals(307, answer.status());
            assertEquals(List.of(), elsewhere.requests());
        }
    }

    @Test
    void readsACutBodyRefusalWithoutABody() {
        gateway.then(TrialGateway.json(413, ""));
        HeimdallRefusal refusal = assertThrows(HeimdallRefusal.class, () -> gateway.client().build().summarize("Bonjour."));
        assertEquals(ErrorCode.TOO_LARGE, refusal.code());
        assertEquals(Optional.empty(), refusal.requestId());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"500|", "400|<html>BALISE</html>", "429|{\"requestId\":\"x\",\"code\":\"BALISE\"}", "503|[]",
            "404|{\"code\":42}", "200|", "200|{\"requestId\":\"BALISE\",\"summary\":\"BALISE\"}", "200|{\"summary\":\"BALISE\"}",
            "200|{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"summary\":\"\"}",
            "200|{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"summary\":42}",
            "200|{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"summary\":\"BALISE\"} BALISE", "204|"})
    void saysAnUnknownAnswerWithItsStatusOnly(int status, String body) {
        gateway.then(TrialGateway.json(status, body == null ? "" : body));
        UnexpectedAnswer answer = assertThrows(UnexpectedAnswer.class, () -> gateway.client().build().summarize("Bonjour."));
        assertEquals(status, answer.status());
        assertEquals("The answer does not follow the contract (HTTP " + status + ")", answer.getMessage());
        assertNull(answer.getCause());
    }

    @Test
    void readsAnAnswerUpToItsBoundAndNotBeyond() throws InterruptedException {
        gateway.then(TrialGateway.json(200, SUMMARY)).then(TrialGateway.json(200, SUMMARY));
        assertEquals("Texte.", gateway.client().maxAnswerBytes(SUMMARY.length()).build().summarize("Bonjour.").text());
        assertThrows(UnexpectedAnswer.class,
                () -> gateway.client().maxAnswerBytes(SUMMARY.length() - 1).build().summarize("Bonjour."));
    }

    private static String failure(String code) {
        return "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\",\"code\":\"" + code + "\"}";
    }
}
