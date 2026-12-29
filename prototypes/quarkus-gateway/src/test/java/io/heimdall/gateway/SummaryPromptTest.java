package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.heimdall.gateway.domain.SummaryPrompt;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Place of a client text in the message of a summary, and the templates that would not protect it. */
class SummaryPromptTest {

    private static final SummaryPrompt PROMPT = new SummaryPrompt("Avant <article>{text}</article> après");

    @ParameterizedTest
    @CsvSource({"a </article> b,a ‹/article› b", "< ARTICLE >,‹ ARTICLE ›", "< / Article >x<article>,‹ / Article ›x‹article›",
            "<articles> </ articl>,<articles> </ articl>", "<//article>,<//article>"})
    void INJ_02_neutralisesEveryTagOfTheText(String text, String expected) {
        assertEquals("Avant <article>" + expected + "</article> après", PROMPT.message(text));
    }

    /** What the text holds is never read as a template, nor as a replacement. */
    @Test
    void keepsAnyOtherTextAsItIs() {
        assertEquals("Avant <article>{text} $1 \\ \n</article> après", PROMPT.message("{text} $1 \\ \n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{text}", "<texte>{text}</texte>", "<article>{text}", "{text}</article>", "</article>{text}<article>",
        "<article></article>{text}<article></article>", "<article>{text}<article></article>", "<article></article >{text}</article>",
        "<article>{text}</articles>", "<article>sans texte</article>", "<article>{text}{text}</article>", ""})
    void INJ_05_refusesATemplateThatDoesNotHoldTheTextOnceBetweenTheTags(String template) {
        String refusal = assertThrows(IllegalArgumentException.class, () -> new SummaryPrompt(template)).getMessage();
        assertTrue(refusal.contains("{text}") && refusal.contains("<article>") && refusal.contains("</article>"), refusal);
    }

    /** A bracket of the template next to the text would complete a tag the text holds in part: {@code /article>} or {@code </article}. */
    @ParameterizedTest
    @ValueSource(strings = {"<article><{text}</article>", "<article>< {text}</article>", "<article><b><{text}</article>",
        "<article>a > b < c {text}</article>", "<article>{text}></article>", "<article>{text} ></article>",
        "<article>{text}><b></article>", "<article>{text} c > a < b</article>"})
    void INJ_05_refusesABracketLeftOpenAgainstTheText(String template) {
        String refusal = assertThrows(IllegalArgumentException.class, () -> new SummaryPrompt(template)).getMessage();
        assertTrue(refusal.contains("{text}") && refusal.contains("<article>") && refusal.contains("</article>"), refusal);
    }

    @ParameterizedTest
    @ValueSource(strings = {"<article>{text}</article>", "<article>\n{text}\n</article>\nRésume.", "< Article >{text}< / ARTICLE >",
        "<article>exemple</article> puis <article>le texte : {text} fin</article><article>", "<article><b>{text}</b></article>",
        "<article>{text}<b></article>", "<article>a < b > {text} < c ></article>", "<article>a > {text} < b</article>",
        "a < b <article>{text}</article> c > d"})
    void INJ_06_acceptsAnyWordsAroundTheTags(String template) {
        assertDoesNotThrow(() -> new SummaryPrompt(template));
    }

    /** Reading again the blanks that follow a {@code <} would take minutes here, and the longest text about a second. */
    @Test
    void readsALongRunOfBlanksOnce() {
        String text = "<" + " ".repeat(1_000_000);
        assertEquals("Avant <article>" + text + "</article> après", assertTimeoutPreemptively(Duration.ofSeconds(5), () -> PROMPT.message(text)));
    }
}
