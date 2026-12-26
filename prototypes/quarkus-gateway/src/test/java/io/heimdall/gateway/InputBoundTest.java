package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.heimdall.gateway.domain.InputBound;
import io.heimdall.gateway.domain.InputBound.Room;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 1,000 tokens of context, 100 of output and 64 of template leave 836 to the texts and the instruction. */
class InputBoundTest {

    private static final InputBound BOUND = new InputBound(1_000, 100);

    @ParameterizedTest
    @CsvSource({"836,0,FITS", "837,0,EXCEEDS", "800,36,FITS", "800,37,NEEDS_COUNT", "836,1,NEEDS_COUNT", "837,1,EXCEEDS", "0,5000,NEEDS_COUNT"})
    void PRS_09_countsAnInstructionInBytesUntilTheEngineCountsIt(long sent, int carried, Room expected) {
        assertEquals(expected, BOUND.decide(sent, 1, carried, OptionalInt.empty()));
    }

    @ParameterizedTest
    @CsvSource({"800,36,FITS", "800,37,EXCEEDS", "836,1,EXCEEDS", "837,1,EXCEEDS"})
    void PRS_08_S1_S2_countsAMeasuredInstructionInTokens(long sent, int counted, Room expected) {
        assertEquals(expected, BOUND.decide(sent, 1, 5_000, OptionalInt.of(counted)));
    }

    @Test
    void PRS_08_addsTheTemplateOfEachFurtherTurn() {
        assertEquals(Room.FITS, BOUND.decide(836 - 2 * 32, 3, 0, OptionalInt.empty()));
        assertEquals(Room.EXCEEDS, BOUND.decide(836 - 2 * 32 + 1, 3, 0, OptionalInt.empty()));
    }
}
