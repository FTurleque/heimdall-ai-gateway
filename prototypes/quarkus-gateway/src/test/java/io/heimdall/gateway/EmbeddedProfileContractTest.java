package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** PRS-02, PRS-05 and PRS-07 through the HTTP contract, with a synthetic EMBEDDED profile. */
@QuarkusTest
@QuarkusTestResource(FakeEngine.class)
@TestProfile(EmbeddedProfileContractTest.Embedded.class)
@Timeout(30)
class EmbeddedProfileContractTest {

    /** The summary calls the profile of {@code profiles/embedded.yaml} and sets no instruction of its own. */
    public static class Embedded implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("heimdall.engine.profile-manifest", "src/test/resources/profiles/embedded.yaml",
                    "heimdall.engine.instruction", "");
        }
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @BeforeEach
    void runtimeWithItsOwnInstruction() throws InterruptedException {
        FakeEngine.reset();
        FakeEngine.set("show", "{\"system\":\"Instruction synthétique intégrée.\"}");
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
