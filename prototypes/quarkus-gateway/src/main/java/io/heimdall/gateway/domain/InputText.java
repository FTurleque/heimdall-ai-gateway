package io.heimdall.gateway.domain;

/** Bounds the contract sets on a text a client sends, whatever the operation. */
public final class InputText {

    /** Bound of a text, in code points. */
    public static final int MAX_LENGTH = 12_000;

    private InputText() {
    }

    /** Tells whether the text has at most {@link #MAX_LENGTH} code points and at least one character that is not a blank. */
    public static boolean accepts(String text) {
        return text != null && text.codePointCount(0, text.length()) <= MAX_LENGTH && !Blank.matches(text);
    }
}
