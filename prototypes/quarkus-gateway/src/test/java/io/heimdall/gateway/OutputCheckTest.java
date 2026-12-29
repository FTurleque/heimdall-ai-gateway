package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.OutputCheck;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class OutputCheckTest {

    @Test
    void countsThePiecesAsTheWholeOutputWithoutItsEdgeBlanks() {
        for (List<String> pieces : List.of(List.of(" \n", " Un", " ", "deux \n", "\t"), List.of("Un deux"),
                List.of("", "é😀", "  ", " fin", ""), List.of("a ", " ", " b "))) {
            String whole = String.join("", pieces).strip();
            int length = whole.codePointCount(0, whole.length());
            assertDoesNotThrow(() -> read(length, pieces), pieces.toString());
            assertEquals(Code.BAD_RESPONSE, failure(() -> read(length - 1, pieces)), pieces.toString());
        }
    }

    @Test
    void countsABlankInsideTheOutputOnceSomethingFollowsIt() {
        OutputCheck check = new OutputCheck(6);
        check.add("Un ");
        check.add("  ");
        check.add("     ");
        assertEquals(Code.BAD_RESPONSE, failure(() -> check.add("d")));
    }

    @Test
    void refusesAnOutputWithoutAnythingButBlanks() {
        for (List<String> pieces : List.of(List.<String>of(), List.of(""), List.of(" ", "\n"), List.of("\u00A0", "\uFEFF"))) {
            assertEquals(Code.BAD_RESPONSE, failure(read(10, pieces)::requireContent), pieces.toString());
        }
        for (List<String> pieces : List.of(List.of("a"), List.of(" ", "a", " "))) {
            assertDoesNotThrow(read(10, pieces)::requireContent, pieces.toString());
        }
    }

    private static OutputCheck read(int maxLength, List<String> pieces) {
        OutputCheck check = new OutputCheck(maxLength);
        pieces.forEach(check::add);
        return check;
    }

    private static Code failure(Executable call) {
        return assertThrows(GatewayFailure.class, call).code();
    }
}
