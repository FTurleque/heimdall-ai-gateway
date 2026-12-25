package io.heimdall.gateway.domain;

import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Engine version of three numbers, with an optional suffix.
 *
 * @param suffix text after the numbers and its separator, empty for a plain version
 */
public record EngineVersion(int major, int minor, int patch, String suffix) {

    private static final Pattern FORM = Pattern.compile("(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})(?:([-+][0-9A-Za-z.+-]{1,40}))?");

    /** Version a text gives, empty when it has another form. */
    public static Optional<EngineVersion> parse(String text) {
        Matcher form = FORM.matcher(text == null ? "" : text);
        if (!form.matches()) {
            return Optional.empty();
        }
        return Optional.of(new EngineVersion(Integer.parseInt(form.group(1)), Integer.parseInt(form.group(2)),
                Integer.parseInt(form.group(3)), form.group(4) == null ? "" : form.group(4)));
    }

    /**
     * Compares number by number. With the same numbers, a suffix never puts a version above the plain one, and two
     * different suffixes have no known order: neither reaches the other.
     */
    public boolean atLeast(EngineVersion minimum) {
        int order = Arrays.compare(new int[] {major, minor, patch}, new int[] {minimum.major, minimum.minor, minimum.patch});
        return order > 0 || order == 0 && (suffix.isEmpty() || suffix.equals(minimum.suffix));
    }
}
