package io.heimdall.gateway.domain;

/**
 * Share of the engine an application may use.
 *
 * @param queued requests waiting at the same time, the running one excluded
 * @param hourlyQuota requests admitted per hour, for every operation alike
 */
public record ClientLimits(int queued, int hourlyQuota) {

    public ClientLimits {
        if (queued < 0 || hourlyQuota < 1) {
            throw new IllegalArgumentException("A non-negative queue and an hourly quota of at least one request are required, not "
                    + queued + " and " + hourlyQuota);
        }
    }
}
