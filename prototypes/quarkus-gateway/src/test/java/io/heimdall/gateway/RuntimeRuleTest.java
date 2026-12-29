package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.PromptStrategy;
import io.heimdall.gateway.domain.RuntimeRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Rule shared by the profile of the summary and the routes of the generation. */
class RuntimeRuleTest {

    @ParameterizedTest
    @CsvSource({"INJECTED,true,false", "EMBEDDED,false,true"})
    void sendsItsOptionsOnlyToARuntimeWithoutAnInstruction(PromptStrategy strategy, boolean options, boolean carriesInstruction) {
        RuntimeRule rule = new RuntimeRule(strategy, 8_192, 400);
        assertEquals(options, rule.sendsOptions());
        assertEquals(carriesInstruction, rule.acceptsRuntime(true));
        assertEquals(!carriesInstruction, rule.acceptsRuntime(false));
    }

    @Test
    void requiresAStrategyAndAnOutputBelowTheContext() {
        assertThrows(IllegalArgumentException.class, () -> new RuntimeRule(null, 8_192, 400));
        for (int output : new int[] {0, -1, 400, 401}) {
            assertThrows(IllegalArgumentException.class, () -> new RuntimeRule(PromptStrategy.INJECTED, 400, output));
        }
        assertDoesNotThrow(() -> new RuntimeRule(PromptStrategy.INJECTED, 400, 399));
        assertDoesNotThrow(() -> new RuntimeRule(PromptStrategy.EMBEDDED, 400, 1));
    }
}
