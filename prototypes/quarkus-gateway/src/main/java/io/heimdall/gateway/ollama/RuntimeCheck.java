package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ModelProfile.Qualification;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Compares the runtime of a published profile with the one it was qualified with, before each call (PID-02, PID-03). A
 * base model has nothing to compare: it costs no call.
 *
 * <p>The engine takes the name of a model, not its digest: a runtime replaced between this check and the call that
 * follows it is seen by the next check only.
 */
final class RuntimeCheck {

    /** Result of the last check of a profile. */
    private enum State {
        CONFORMING, ANOTHER_DIGEST, ENGINE_TOO_OLD
    }

    private static final System.Logger LOG = System.getLogger(RuntimeCheck.class.getName());

    private final EngineModels models;
    private final Map<ModelProfile, State> states = new ConcurrentHashMap<>();

    RuntimeCheck(EngineModels models) {
        this.models = models;
    }

    /**
     * @param deadline end of the caller, as {@link System#nanoTime()}
     * @throws GatewayFailure UNAVAILABLE for a runtime the engine does not hold, that has another digest, or an engine
     *         older than the declared one; BAD_RESPONSE or TIMEOUT
     */
    void require(ModelProfile profile, long deadline) throws InterruptedException {
        if (profile.qualification().isEmpty()) {
            return;
        }
        Qualification qualified = profile.qualification().get();
        String digest = models.digest(profile.model(), Deadlines.until(deadline)).orElseThrow(() -> new GatewayFailure(Code.UNAVAILABLE));
        State state = State.CONFORMING;
        if (!qualified.runsDigest(digest)) {
            state = State.ANOTHER_DIGEST;
        } else if (qualified.minimumEngineVersion().isPresent() && !qualified.runsEngine(models.version(Deadlines.until(deadline)))) {
            state = State.ENGINE_TOO_OLD;
        }
        report(profile, state);
        if (state != State.CONFORMING) {
            throw new GatewayFailure(Code.UNAVAILABLE);
        }
    }

    /** Logs changes of state only, with the profile and the cause, never a digest nor the name of the runtime. */
    private void report(ModelProfile profile, State state) {
        State previous = states.put(profile, state);
        if (state == previous || previous == null && state == State.CONFORMING) {
            return;
        }
        if (state == State.CONFORMING) {
            LOG.log(Level.INFO, "profile runtime accepted again: profile={0} version={1}", profile.id(), profile.version());
        } else {
            LOG.log(Level.WARNING, "profile runtime refused: profile={0} version={1} cause={2}", profile.id(), profile.version(), state);
        }
    }
}
