package io.heimdall.gateway.domain;

/** Place of a token of an application. The rank changes neither its rights, its queue nor its quota: it only shows in the log. */
public enum TokenRank {

    /** Token the application holds outside any replacement. */
    CURRENT,

    /** Token that replaces the current one, valid beside it for the time of the replacement. */
    NEXT
}
