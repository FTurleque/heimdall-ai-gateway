package io.heimdall.client;

/** No connection to the gateway could be opened: nothing was sent. */
public final class GatewayUnreachable extends HeimdallException {

    private static final long serialVersionUID = 1L;

    GatewayUnreachable() {
        super("The gateway cannot be reached; nothing was sent");
    }
}
