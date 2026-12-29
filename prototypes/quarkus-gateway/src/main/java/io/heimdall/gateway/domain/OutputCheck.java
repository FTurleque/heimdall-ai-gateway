package io.heimdall.gateway.domain;

import io.heimdall.gateway.domain.GatewayFailure.Code;

/**
 * What every operation requires of the text a model produces, received whole or piece by piece: a bounded length, in code
 * points, and something else than blanks. The blanks at the two edges, which {@link String#strip} removes, do not count.
 */
public final class OutputCheck {

    /** Longest output of a summary, and of a usage that declares none, in code points. The contract publishes it. */
    public static final int COMMON_OUTPUT_LENGTH = 4_000;

    private final int maxLength;
    private int counted;
    /** Blanks that end the pieces so far: they count once a later piece carries something else. */
    private int trailing;
    private boolean blank = true;

    /** @param maxLength longest output accepted, in code points */
    public OutputCheck(int maxLength) {
        this.maxLength = maxLength;
    }

    /** @throws GatewayFailure BAD_RESPONSE once the output, this piece included, exceeds the bound */
    public void add(String piece) {
        String rest = counted == 0 ? piece.stripLeading() : piece;
        String kept = rest.stripTrailing();
        if (!kept.isEmpty()) {
            counted += trailing + codePoints(kept);
            trailing = 0;
        }
        trailing += codePoints(rest) - codePoints(kept);
        if (counted > maxLength) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
        blank = blank && Blank.matches(piece);
    }

    /** @throws GatewayFailure BAD_RESPONSE for an output that ended without anything but blanks */
    public void requireContent() {
        if (blank) {
            throw new GatewayFailure(Code.BAD_RESPONSE);
        }
    }

    private static int codePoints(String text) {
        return text.codePointCount(0, text.length());
    }
}
