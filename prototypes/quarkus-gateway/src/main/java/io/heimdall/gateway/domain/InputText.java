package io.heimdall.gateway.domain;

import java.util.regex.Pattern;

/** Bounds the contract sets on a text a client sends, whatever the operation. */
public final class InputText {

    /** Bound of a text, in code points. */
    public static final int MAX_LENGTH = 12_000;

    /** The {@code \S} of the contract pattern: any character but the white space and line terminators of ECMAScript. */
    private static final Pattern NOT_BLANK =
            Pattern.compile("[^\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]");

    private InputText() {
    }

    /** Tells whether the text has at most {@link #MAX_LENGTH} code points and at least one character that is not a blank. */
    public static boolean accepts(String text) {
        return text != null && text.codePointCount(0, text.length()) <= MAX_LENGTH && NOT_BLANK.matcher(text).find();
    }
}
