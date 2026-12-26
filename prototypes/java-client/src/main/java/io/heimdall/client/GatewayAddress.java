package io.heimdall.client;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Where the client may send a token and a text: loopback, or a host the application names on purpose, such as the gateway
 * of an internal container network (SEC-001).
 */
final class GatewayAddress {

    static final URI LOCAL = URI.create("http://127.0.0.1:8085");

    /** Literals only: another name could resolve anywhere. */
    private static final Pattern LOOPBACK = Pattern.compile("localhost|127(\\.\\d{1,3}){3}|\\[::1]");
    private static final int MAX_PORT = 65_535;

    private GatewayAddress() {
    }

    /**
     * @return the address, without path
     * @throws IllegalArgumentException for an address that is not plain http(s), or whose host is neither loopback nor
     *         allowed; the message leaves the address out, because it may hold credentials
     */
    static URI checked(URI address, Set<String> allowedHosts) {
        String scheme = address.getScheme();
        String host = address.getHost();
        String path = address.getPath();
        boolean plain = ("http".equals(scheme) || "https".equals(scheme)) && host != null && (path.isEmpty() || "/".equals(path))
                && address.getUserInfo() == null && address.getQuery() == null && address.getFragment() == null
                && address.getPort() != 0 && address.getPort() <= MAX_PORT;
        if (!plain) {
            throw new IllegalArgumentException("The gateway address is a scheme, http or https, a host and a port, and nothing else");
        }
        String name = host.toLowerCase(Locale.ROOT);
        if (!LOOPBACK.matcher(name).matches() && !allowedHosts.contains(name)) {
            throw new IllegalArgumentException("The gateway host is neither loopback nor allowed by allowHost");
        }
        return address.resolve("/");
    }
}
