package io.heimdall.gateway.domain;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Life cycle of a profile, as its manifest publishes it. The operator chooses which statuses are served (PID-01). */
public enum ProfileStatus {
    DESIGN, EXPERIMENTAL, CANDIDATE, STABLE, DEPRECATED, RETIRED;

    /** Statuses no server admits: a profile not qualified yet, and one withdrawn. */
    private static final Set<ProfileStatus> NEVER_SERVED = EnumSet.of(DESIGN, RETIRED);

    /** Name written in a manifest and in the configuration. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Status of a label, empty for any other text. */
    public static Optional<ProfileStatus> of(String label) {
        for (ProfileStatus status : values()) {
            if (status.label().equals(label)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }

    /**
     * Statuses an operator admits.
     *
     * @throws IllegalArgumentException for an empty list, a text that is no status, or a status that is never served
     */
    public static Set<ProfileStatus> admitted(Collection<String> labels) {
        Set<ProfileStatus> admitted = EnumSet.noneOf(ProfileStatus.class);
        for (String label : labels) {
            admitted.add(of(label.strip()).filter(status -> !NEVER_SERVED.contains(status)).orElseThrow(
                    () -> new IllegalArgumentException("only experimental, candidate, stable and deprecated can be admitted")));
        }
        if (admitted.isEmpty()) {
            throw new IllegalArgumentException("at least one status is required");
        }
        return admitted;
    }
}
