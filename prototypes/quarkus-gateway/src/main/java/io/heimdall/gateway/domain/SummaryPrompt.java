package io.heimdall.gateway.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * User message of a summary: the text of the client between two tags, with what the operator writes around them. No text
 * can hold one of these tags, so that none leaves the place the instruction gives it (INJ-02).
 *
 * @param template message that holds {@value #TEXT_PLACEHOLDER} once, between {@value #OPENING_TAG} and {@value #CLOSING_TAG}
 */
public record SummaryPrompt(String template) {

    /** Place of the client text in the template. */
    static final String TEXT_PLACEHOLDER = "{text}";
    static final String OPENING_TAG = "<article>";
    static final String CLOSING_TAG = "</article>";

    /** Either tag, as loosely as a model may read it. Possessive: a text of blanks after a {@code <} is read only once. */
    private static final Pattern TAG = Pattern.compile("<(\\s*+(/\\s*+)?+article\\s*+)>", Pattern.CASE_INSENSITIVE);
    /** Group of {@link #TAG} that only a closing tag fills. */
    private static final int SLASH = 2;

    /**
     * @throws IllegalArgumentException for a template that does not hold the text once between the tags, or leaves a bracket
     *         open against it (INJ-05)
     */
    public SummaryPrompt {
        int position = template.indexOf(TEXT_PLACEHOLDER);
        if (position < 0 || position != template.lastIndexOf(TEXT_PLACEHOLDER) || !opensLast(template.substring(0, position))
                || !closesFirst(template.substring(position + TEXT_PLACEHOLDER.length()))) {
            throw new IllegalArgumentException("the template must hold " + TEXT_PLACEHOLDER + " exactly once, between " + OPENING_TAG
                    + " and " + CLOSING_TAG + ", with no angle bracket left open before or after it");
        }
    }

    /** Message for one text. */
    public String message(String text) {
        return template.replace(TEXT_PLACEHOLDER, TAG.matcher(text).replaceAll("‹$1›"));
    }

    /** The last tag opens, and no {@code <} follows it without its {@code >}: the text could end that one as a closing tag. */
    private static boolean opensLast(String before) {
        boolean open = false;
        for (Matcher tag = TAG.matcher(before); tag.find();) {
            open = tag.group(SLASH) == null;
        }
        return open && !before.substring(before.lastIndexOf('>')).contains("<");
    }

    /** The first tag closes, and no {@code >} precedes it without its {@code <}: it could end a closing tag the text begins. */
    private static boolean closesFirst(String after) {
        Matcher tag = TAG.matcher(after);
        return tag.find() && tag.group(SLASH) != null && opensBeforeItCloses(after.substring(0, tag.start()));
    }

    private static boolean opensBeforeItCloses(String words) {
        int close = words.indexOf('>');
        return close < 0 || words.lastIndexOf('<', close) >= 0;
    }
}
