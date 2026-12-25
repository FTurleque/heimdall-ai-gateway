package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Bound in bytes of an engine answer: the common one up to the common length, then one that grows with it (BRN-02). */
class EngineBytesTest {

    @ParameterizedTest
    @CsvSource({"1,1048576", "4000,1048576", "4001,1048832", "8000,2072576", "2147483647,2147483647"})
    void growsWithTheLengthOfTheOutputAndStaysBounded(int maxOutputLength, int expected) {
        assertEquals(expected, OllamaAdapter.engineBytes(maxOutputLength));
    }
}
