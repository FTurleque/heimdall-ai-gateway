package io.heimdall.gateway.ollama;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class StrippedLengthTest {

    @Test
    void countsThePiecesAsTheWholeOutputWithoutItsEdgeBlanks() {
        for (List<String> pieces : List.of(List.of(" \n", " Un", " ", "deux \n", "\t"), List.of("Un deux"), List.of(" ", "\n"),
                List.of("", "é😀", "  ", " fin", ""), List.of("a ", " ", " b "))) {
            StrippedLength length = new StrippedLength();
            int last = 0;
            for (String piece : pieces) {
                last = length.add(piece);
            }
            String whole = String.join("", pieces).strip();
            assertEquals(whole.codePointCount(0, whole.length()), last, pieces.toString());
        }
    }

    @Test
    void countsABlankInsideTheOutputOnceSomethingFollowsIt() {
        StrippedLength length = new StrippedLength();
        assertEquals(2, length.add("Un "));
        assertEquals(2, length.add("  "));
        assertEquals(7, length.add("de"));
    }
}
