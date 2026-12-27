package io.heimdall.gateway;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.heimdall.gateway.domain.AdmissionGate;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import jakarta.inject.Inject;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** PRS-02, PRS-05 and PRS-07 through the HTTP contract, with a synthetic EMBEDDED profile. */
@QuarkusTest
@TestProfile(EmbeddedProfileContractTest.Embedded.class)
@Timeout(30)
class EmbeddedProfileContractTest {

    private static final String OWN_INSTRUCTION = "{\"system\":\"Instruction synthétique intégrée.\"}";

    /** The summary calls the profile of {@code profiles/embedded.yaml} and sets no instruction of its own. */
    public static class Embedded implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.engine.profile-manifest", "src/test/resources/profiles/embedded.yaml",
                    "heimdall.engine.instruction", "");
        }

        /** The warm-up happens at start-up: the engine must already describe this runtime. */
        @Override
        public List<TestResourceEntry> testResources() {
            return List.of(new TestResourceEntry(FakeEngine.class, Map.of("show", OWN_INSTRUCTION)));
        }

        @Override
        public boolean disableGlobalTestResources() {
            return true;
        }
    }

    @Inject
    AdmissionGate gate;

    private static final ObjectMapper JSON = new ObjectMapper();

    @BeforeEach
    void runtimeWithItsOwnInstruction() throws InterruptedException {
        FakeEngine.reset();
        FakeEngine.set("show", OWN_INSTRUCTION);
        PromptStrategyContractTest.awaitReadiness(200);
    }

    @Test
    void sendsTheTextAloneWithoutOptions() throws IOException {
        List<String> lines = PromptStrategyContractTest.capture(() -> PromptStrategyContractTest.summarize().statusCode(200));
        JsonNode body = JSON.readTree(FakeEngine.get("body"));
        assertEquals(1, body.path("messages").size());
        assertEquals("user", body.path("messages").get(0).path("role").asText());
        for (String field : new String[] {"system", "template", "options"}) {
            assertFalse(body.has(field), field);
        }
        assertFalse(FakeEngine.get("body").contains("Tu résumes"), "the instruction of the operation stays out");
        String line = lines.stream().filter(entry -> entry.startsWith("summary ")).findFirst().orElseThrow();
        assertTrue(line.contains("profile=essai-embedded version=0.1.0 strategy=EMBEDDED"), line);
    }

    /** The runtime of the profile sets its context: another one than the profile declares is no reason to load again. */
    @Test
    void CHM_01_S4_loadsNothingWhateverTheContextInMemory() {
        FakeEngine.set("loaded", "{\"models\":[{\"name\":\"approved-model\",\"context_length\":8192}]}");
        PromptStrategyContractTest.summarize().statusCode(200);
        assertEquals(0, FakeEngine.loads());
    }

    @Test
    void PID_05_namesTheProfileOfASummaryAndOfNoRefusal() {
        PromptStrategyContractTest.summarize().statusCode(200).header("Heimdall-Profile", equalTo("essai-embedded@0.1.0"));
        PromptStrategyContractTest.summarizeText(" ").statusCode(400).header("Heimdall-Profile", nullValue());
        FakeEngine.set("status", "500");
        PromptStrategyContractTest.summarize().statusCode(503).header("Heimdall-Profile", nullValue());
    }

    @Test
    void PID_02_S4_refusesTheSummariesOfAReplacedRuntimeUntilItIsRestored() throws InterruptedException {
        FakeEngine.set("runtime.digest", FakeEngine.OTHER_DIGEST);
        PromptStrategyContractTest.summarize().statusCode(503);
        PromptStrategyContractTest.awaitReadiness(503);
        PromptStrategyContractTest.summarize().statusCode(503).body("code", equalTo("UNAVAILABLE"));
        assertEquals(0, FakeEngine.calls());
        FakeEngine.set("runtime.digest", FakeEngine.DIGEST);
        PromptStrategyContractTest.awaitReadiness(200);
        PromptStrategyContractTest.summarize().statusCode(200);
    }

    @Test
    void PID_02_endsASummaryWhoseEngineKeepsItsDigestBack() {
        FakeEngine.set("tags.hold", "1");
        PromptStrategyContractTest.summarize().statusCode(504).body("code", equalTo("TIMEOUT")).header("Heimdall-Profile", nullValue());
        assertEquals(0, FakeEngine.calls());
        assertEquals(0, gate.active());
        FakeEngine.set("tags.hold", "0");
        PromptStrategyContractTest.summarize().statusCode(200);
    }

    /** The manifest of this profile declares no minimum version. */
    @Test
    void PID_03_S3_ignoresTheVersionOfTheEngineWhenNoneIsDeclared() {
        FakeEngine.set("version", "0.0.1");
        PromptStrategyContractTest.summarize().statusCode(200);
        assertEquals("0", FakeEngine.get("version.calls"));
    }

    @Test
    void refusesATextBeyondTheContextOfTheProfile() {
        // 4,000 characters fit the 8,192 tokens of the base model, not the 4,096 of the profile.
        PromptStrategyContractTest.summarizeText("a".repeat(4_000)).statusCode(422);
        assertEquals(0, FakeEngine.calls());
    }

    @Test
    void anEmbeddedRuntimeWithoutInstructionIsNotReady() throws InterruptedException {
        FakeEngine.set("show", "{}");
        PromptStrategyContractTest.awaitReadiness(503);
        PromptStrategyContractTest.summarize().statusCode(503);
        assertEquals(0, FakeEngine.calls());
    }
}
