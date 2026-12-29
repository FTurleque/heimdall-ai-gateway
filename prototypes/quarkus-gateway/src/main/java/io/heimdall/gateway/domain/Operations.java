package io.heimdall.gateway.domain;

import java.util.Set;

/** Names of the operations a client can be granted, as written in the server policy. */
public final class Operations {

    /** Local summary of a text. */
    public static final String SUMMARY = "summary";
    /** Local vectors of a batch of texts. */
    public static final String VECTORS = "vectors";
    /** Local generation from the instruction and the text of an application. */
    public static final String GENERATION = "generation";

    /** Reading of the usage counters of every application, for the operator. */
    public static final String METRICS = "metrics";

    /** Every operation above: the server policy can grant no other. */
    public static final Set<String> OFFERED = Set.of(SUMMARY, VECTORS, GENERATION, METRICS);

    private Operations() {
    }
}
