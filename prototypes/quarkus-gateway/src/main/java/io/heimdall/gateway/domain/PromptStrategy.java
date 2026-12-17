package io.heimdall.gateway.domain;

/** Owner of the system instruction of a called model (ARCH-005). */
public enum PromptStrategy {

    /** The runtime carries the instruction that Watchtower wrote and qualified: the service sends none. */
    EMBEDDED,

    /** The service sends the instruction of its operation: the runtime must carry none. */
    INJECTED
}
