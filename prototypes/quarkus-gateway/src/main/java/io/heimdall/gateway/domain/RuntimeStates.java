package io.heimdall.gateway.domain;

import java.lang.System.Logger.Level;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Last state of the runtime of each published profile. Logs changes of state only, with the profile and the cause, never
 * a digest nor the name of the runtime.
 */
public final class RuntimeStates {

    /** Result of the comparison of a runtime with the one its profile was qualified with. */
    public enum State {
        CONFORMING, ANOTHER_DIGEST, ENGINE_TOO_OLD
    }

    private final System.Logger log;
    private final Map<Object, State> states = new ConcurrentHashMap<>();

    /** @param log category of the class that compares the runtimes */
    public RuntimeStates(System.Logger log) {
        this.log = log;
    }

    /**
     * Keeps the state of a profile.
     *
     * @param profile the whole profile: two manifests of the same name keep their own state
     * @param id identifier of the profile, for the log
     * @param version version of the profile, for the log
     * @throws GatewayFailure UNAVAILABLE unless the runtime conforms
     */
    public void require(Object profile, String id, String version, State state) {
        State previous = states.put(profile, state);
        if (state == State.CONFORMING) {
            if (previous != null && previous != state) {
                log.log(Level.INFO, "profile runtime accepted again: profile={0} version={1}", id, version);
            }
            return;
        }
        if (state != previous) {
            log.log(Level.WARNING, "profile runtime refused: profile={0} version={1} cause={2}", id, version, state);
        }
        throw new GatewayFailure(GatewayFailure.Code.UNAVAILABLE);
    }
}
