package io.heimdall.gateway;

import static io.heimdall.gateway.InstructionCountContractTest.ROOM;
import static io.heimdall.gateway.InstructionCountContractTest.await;
import static io.heimdall.gateway.InstructionCountContractTest.awaitMeasure;
import static io.heimdall.gateway.InstructionCountContractTest.deferUntilMeasured;
import static io.heimdall.gateway.InstructionCountContractTest.post;
import static io.heimdall.gateway.InstructionCountContractTest.refused;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.heimdall.gateway.application.InstructionMeter;
import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Measure of an instruction once a refresh period has passed since its failure (PRS-09), through the HTTP contract. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(InstructionRetryContractTest.ShortPeriod.class)
@Timeout(30)
class InstructionRetryContractTest {

    /** The same usages, with a period that ends during a test. */
    public static class ShortPeriod extends InstructionCountContractTest.LongInstructions {
        @Override
        public Map<String, String> getConfigOverrides() {
            Map<String, String> settings = new HashMap<>(super.getConfigOverrides());
            settings.put("heimdall.engine.refresh-period", "50ms");
            return settings;
        }
    }

    @Inject
    AdmissionGate gate;

    @BeforeEach
    void longInstruction() throws InterruptedException {
        InstructionCountContractTest.prepare(gate);
    }

    @AfterEach
    void release() throws InterruptedException {
        InstructionCountContractTest.finish(gate);
    }

    @Test
    void PRS_09_S5_measuresAgainAfterThePeriodAndLogsTheChangesOfCause() throws InterruptedException {
        try (LogCapture log = new LogCapture(InstructionMeter.class.getName())) {
            FakeEngine.set("count.status", "500");
            deferUntilMeasured(gate, "relance", 1);
            deferUntilMeasured(gate, "relance", 2);
            FakeEngine.set("count.status", "200");
            FakeEngine.set("count.answer", FakeEngine.COMPLETE);
            deferUntilMeasured(gate, "relance", 3);
            FakeEngine.set("count.answer", FakeEngine.counted(1_000));
            deferUntilMeasured(gate, "relance", 4);
            await(() -> log.lines().size() >= 3);
            assertEquals(List.of("profile instruction not counted: profile=essai-relance version=0.1.0 cause=UNAVAILABLE",
                    "profile instruction not counted: profile=essai-relance version=0.1.0 cause=BAD_RESPONSE",
                    "profile instruction counted: profile=essai-relance version=0.1.0 tokens=1000"), log.lines());
        }
        post("relance", ROOM).statusCode(200);
    }

    @Test
    void PRS_08_S4_dropsTheCountOfARuntimeReplacedDuringTheMeasure() throws InterruptedException {
        FakeEngine.set("count.hold", "1");
        refused(post("remplace", ROOM), 503, "UNAVAILABLE");
        await(() -> FakeEngine.counts() == 1);
        FakeEngine.set("runtime.digest", FakeEngine.OTHER_DIGEST);
        FakeEngine.set("count.hold", "0");
        awaitMeasure(gate, 1);
        FakeEngine.set("runtime.digest", FakeEngine.DIGEST);
        deferUntilMeasured(gate, "remplace", 2);
        post("remplace", ROOM).statusCode(200);
    }
}
