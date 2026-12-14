package io.heimdall.gateway.ollama;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Local destination policy. A start that would send content elsewhere fails: loopback is accepted, and any other host
 * only when the operator names it, for an isolated container network.
 */
final class EngineAddress {

    /** Literals only: a name resolved later could point anywhere. */
    private static final Pattern LOOPBACK = Pattern.compile("localhost|127(\\.\\d{1,3}){3}|\\[::1]");
    /** Ollama marks the models it runs remotely with a {@code cloud} tag or suffix. */
    private static final Pattern CLOUD_MODEL = Pattern.compile(".*[:-]cloud");

    private EngineAddress() {
    }

    static void check(URI engine, String model, Set<String> allowedHosts) {
        String scheme = engine.getScheme();
        String host = engine.getHost();
        if (!("http".equals(scheme) || "https".equals(scheme)) || host == null || engine.getUserInfo() != null
                || engine.getQuery() != null || engine.getFragment() != null) {
            throw new IllegalStateException("The engine URL must be a plain http(s) address");
        }
        if (!LOOPBACK.matcher(host.toLowerCase(Locale.ROOT)).matches() && !allowedHosts.contains(host)) {
            throw new IllegalStateException("The engine host is neither loopback nor listed in heimdall.engine.allowed-hosts");
        }
        if (CLOUD_MODEL.matcher(model.toLowerCase(Locale.ROOT)).matches()) {
            throw new IllegalStateException("A cloud model cannot be the approved model");
        }
    }
}
