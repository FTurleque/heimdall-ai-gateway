package io.heimdall.gateway.domain;

/** How the engine ended an output it sent piece by piece. */
public enum StreamEnd {

    /** Normal stop: the pieces sent make the whole output. */
    COMPLETE,

    /** Stop at the token bound of the route: the pieces sent are the beginning of the output only. */
    TRUNCATED
}
