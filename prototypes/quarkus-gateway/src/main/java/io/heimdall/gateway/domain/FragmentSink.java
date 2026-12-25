package io.heimdall.gateway.domain;

/** Receives the output of a generation piece by piece, in the order the engine produces it. */
@FunctionalInterface
public interface FragmentSink {

    /** @param fragment next piece of the output, never empty */
    void accept(String fragment);
}
