package io.heimdall.gateway.domain;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Model an operation calls, the owner of its system instruction and the bounds it was qualified with.
 *
 * @param id profile identifier, or the model name for a base model
 * @param version profile version, {@value #BASE_VERSION} for a base model
 * @param model runtime name in the engine
 * @param strategy owner of the system instruction
 * @param contextTokens context size of the runtime
 * @param outputTokens tokens reserved for the answer
 * @param qualification what Watchtower published about the profile, empty for a base model
 */
public record ModelProfile(String id, String version, String model, PromptStrategy strategy, int contextTokens,
        int outputTokens, Optional<Qualification> qualification) {

    /**
     * What a manifest publishes about the runtime its profile was qualified with (ARCH-011).
     *
     * @param runtimeDigest digest of the runtime, whole or by its first characters; empty when the manifest declares none
     * @param minimumEngineVersion oldest engine that serves the profile, empty when the manifest declares none
     */
    public record Qualification(ProfileStatus status, Optional<String> runtimeDigest, Optional<EngineVersion> minimumEngineVersion) {

        /** Twelve characters, the length of the short identifiers of the engine, tell apart the runtimes of a machine. */
        private static final Pattern DIGEST = Pattern.compile("[0-9a-f]{12,64}");
        private static final Pattern WHOLE_DIGEST = Pattern.compile("[0-9a-f]{64}");

        public Qualification {
            if (status == null || runtimeDigest.isPresent() && !isDigest(runtimeDigest.get())) {
                throw new IllegalArgumentException("Incomplete qualification");
            }
        }

        /**
         * Refuses a status the server does not admit (PID-01).
         *
         * @param id identifier of the profile, for the message
         * @param version version of the profile, for the message
         * @throws IllegalStateException naming the profile and its status
         */
        void requireAdmitted(Set<ProfileStatus> admitted, String id, String version) {
            if (!admitted.contains(status)) {
                throw new IllegalStateException("The status " + status.label() + " of the profile " + id + " " + version + " is not admitted");
            }
        }

        /** Tells whether a text can declare a digest: 12 to 64 lower-case hexadecimal characters. */
        public static boolean isDigest(String text) {
            return text != null && DIGEST.matcher(text).matches();
        }

        /** Tells whether a text is a whole digest: 64 lower-case hexadecimal characters. */
        public static boolean isWholeDigest(String text) {
            return text != null && WHOLE_DIGEST.matcher(text).matches();
        }

        /** Tells whether the whole digest of a runtime starts with the declared one. No declared digest accepts none (PID-02). */
        public boolean runsDigest(String digest) {
            return isWholeDigest(digest) && runtimeDigest.filter(digest::startsWith).isPresent();
        }

        /** Tells whether an engine is recent enough. An unreadable version is not, once a minimum is declared (PID-03). */
        public boolean runsEngine(String version) {
            return minimumEngineVersion.isEmpty()
                    || EngineVersion.parse(version).filter(engine -> engine.atLeast(minimumEngineVersion.get())).isPresent();
        }
    }

    /** Version of a model called directly, outside any profile. */
    public static final String BASE_VERSION = "base";

    public ModelProfile {
        if (blank(id) || blank(version) || blank(model) || strategy == null || outputTokens <= 0
                || outputTokens >= contextTokens || qualification == null) {
            throw new IllegalArgumentException("Incomplete model profile");
        }
    }

    /** A base model called directly runs the instruction of the operation. */
    public static ModelProfile base(String model, int contextTokens, int outputTokens) {
        return new ModelProfile(model, BASE_VERSION, model, PromptStrategy.INJECTED, contextTokens, outputTokens, Optional.empty());
    }

    /** Name of a published profile, {@code id@version}: it holds neither the runtime nor its digest (PID-05). */
    public Optional<String> label() {
        return qualification.map(published -> id + "@" + version);
    }

    /**
     * Refuses a profile whose status the server does not admit (PID-01). A base model has no status.
     *
     * @throws IllegalStateException naming the profile and its status
     */
    public void requireAdmitted(Set<ProfileStatus> admitted) {
        qualification.ifPresent(published -> published.requireAdmitted(admitted, id, version));
    }

    /**
     * Refuses a second owner of the instruction (PRS-04). The message names the operation and the profile, never the
     * instruction.
     *
     * @param instructionSet whether the operation configures an instruction
     */
    public void requireInstructionOwner(String operation, boolean instructionSet) {
        if (instructionSet != (strategy == PromptStrategy.INJECTED)) {
            throw new IllegalStateException("Operation " + operation + (instructionSet ? " sets" : " lacks")
                    + " an instruction for the " + strategy + " profile " + id);
        }
    }

    /** Messages of one request: the instruction travels only when the service owns it (PRS-02, PRS-03). */
    public List<ChatMessage> messages(String instruction, String user) {
        ChatMessage text = new ChatMessage(ChatMessage.USER, user);
        return strategy == PromptStrategy.EMBEDDED ? List.of(text) : List.of(new ChatMessage(ChatMessage.SYSTEM, instruction), text);
    }

    /** A profile with its own instruction runs with the generation parameters Watchtower qualified (PRS-07). */
    public boolean sendsOptions() {
        return strategy == PromptStrategy.INJECTED;
    }

    /** An EMBEDDED runtime carries its instruction; an INJECTED one carries none. */
    public boolean acceptsRuntime(boolean carriesInstruction) {
        return carriesInstruction == (strategy == PromptStrategy.EMBEDDED);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
