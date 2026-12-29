package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Client that leaves while the simulated engine loads the model of its request (CHM-01, CHM-02), for each operation. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(QueueCancellationTest.Patient.class)
@Timeout(30)
class LoadDepartureContractTest {

    private static final String GENERATION_BODY = "{\"usage\":\"analyse\",\"instruction\":\"Consigne.\",\"text\":\"Un texte.\"}";

    enum Operation {
        VEC_09_S4("/v1/vectors", "test-token-minos-test-token-minos", "application/json", "{\"texts\":[\"Un texte.\"]}", "vector.loads", "Vector"),
        GNR_08_S4("/v1/generations", "test-token-atlas-test-token-atlas", "application/json", GENERATION_BODY, "loads", "Generation"),
        DLG_07_S3("/v1/generations", "test-token-atlas-test-token-atlas", "text/event-stream", GENERATION_BODY, "loads", "Generation");

        private final String path;
        private final String token;
        private final String accepted;
        private final String body;
        private final String loads;
        private final String resource;

        Operation(String path, String token, String accepted, String body, String loads, String resource) {
            this.path = path;
            this.token = token;
            this.accepted = accepted;
            this.body = body;
            this.loads = loads;
            this.resource = resource;
        }

        int loads() {
            return Integer.parseInt(FakeEngine.get(loads));
        }

        String request(URI server) {
            return "POST " + path + " HTTP/1.1\r\nHost: " + server.getHost() + ":" + server.getPort()
                    + "\r\nContent-Type: application/json\r\nAccept: " + accepted + "\r\nAuthorization: Bearer " + token
                    + "\r\nContent-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + body;
        }
    }

    @Inject
    AdmissionGate gate;

    @TestHTTPResource
    URI server;

    @BeforeEach
    void coldEngine() throws InterruptedException {
        FakeEngine.reset();
        PromptStrategyContractTest.awaitReadiness(200);
        await(() -> gate.active() + gate.queued() == 0);
        FakeEngine.reset();
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"other\"}]}");
    }

    @AfterEach
    void release() {
        FakeEngine.set("load.hold", "0");
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void keepsTheSlotOfAClientThatLeavesUntilTheLoadEnds(Operation operation) throws IOException, InterruptedException {
        FakeEngine.set("load.hold", "1");
        try (LogCapture log = new LogCapture("io.heimdall.gateway.rest." + operation.resource + "Resource")) {
            try (RawConnection client = new RawConnection(server)) {
                client.write(operation.request(server));
                await(() -> operation.loads() == 1);
            }
            await(() -> log.lines().stream().anyMatch(line -> line.contains("outcome=CANCELLED")));
        }
        assertEquals(1, gate.active(), "the load keeps the slot");
        FakeEngine.set("load.hold", "0");
        await(() -> gate.active() == 0);
        assertEquals(1, operation.loads());
        assertEquals(0, FakeEngine.calls() + FakeEngine.embedCalls());
    }

    /** Bounded by the time limit of the test. */
    private static void await(BooleanSupplier condition) throws InterruptedException {
        while (!condition.getAsBoolean()) {
            Thread.sleep(5);
        }
    }
}
