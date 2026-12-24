package io.heimdall.gateway.domain;

import java.util.regex.Pattern;

/** What the contract takes as a blank text, in a request as in an answer. */
public final class Blank {

    /** The {@code \S} of the contract pattern: any character but the white space and line terminators of ECMAScript. */
    private static final Pattern NOT_BLANK =
            Pattern.compile("[^\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]");

    private Blank() {
    }

    /** Tells whether the text is empty or holds only blanks. */
    public static boolean matches(String text) {
        return !NOT_BLANK.matcher(text).find();
    }
}
