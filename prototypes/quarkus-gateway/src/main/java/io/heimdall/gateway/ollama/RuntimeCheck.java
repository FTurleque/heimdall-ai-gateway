package io.heimdall.gateway.ollama;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.ModelProfile;
import io.heimdall.gateway.domain.ModelProfile.Qualification;
import io.heimdall.gateway.domain.RuntimeStates;
import io.heimdall.gateway.domain.RuntimeStates.State;

/**
 * Compares the runtime of a published profile with the one it was qualified with, before each call (PID-02, PID-03). A
 * base model has nothing to compare: it costs no call.
 *
 * <p>The engine takes the name of a model, not its digest: a runtime replaced between this check and the call that
 * follows it is seen by the next check only.
 */
final class RuntimeCheck {

    private final EngineModels models;
    private final RuntimeStates states = new RuntimeStates(System.getLogger(RuntimeCheck.class.getName()));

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
        states.require(profile, profile.id(), profile.version(), state);
    }
}
