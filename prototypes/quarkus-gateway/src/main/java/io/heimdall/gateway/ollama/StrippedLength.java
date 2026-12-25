package io.heimdall.gateway.ollama;

/**
 * Length of an output received piece by piece, in code points, without the blanks at its two edges: what
 * {@link String#strip} leaves of the whole output.
 */
final class StrippedLength {

    private int counted;
    /** Blanks that end the pieces so far: they count once a later piece carries something else. */
    private int trailing;

    /** @return the length of the output up to this piece included */
    int add(String piece) {
        String rest = counted == 0 ? piece.stripLeading() : piece;
        String kept = rest.stripTrailing();
        if (!kept.isEmpty()) {
            counted += trailing + codePoints(kept);
            trailing = 0;
        }
        trailing += codePoints(rest) - codePoints(kept);
        return counted;
    }

    private static int codePoints(String text) {
        return text.codePointCount(0, text.length());
    }
}
