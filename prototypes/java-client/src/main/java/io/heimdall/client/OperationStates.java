package io.heimdall.client;

/**
 * Which operations the gateway can serve. It says nothing of the rights of an application, and a model of vectors or of a
 * usage may still have to load.
 */
public record OperationStates(boolean summary, boolean vectors, boolean generation) {
}
