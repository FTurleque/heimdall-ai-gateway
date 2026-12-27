package io.heimdall.gateway.domain;

/**
 * Brings the model of a request into memory. An engine calls it once the request passed every check and before its
 * inference, so that a refused request evicts no model.
 */
@FunctionalInterface
public interface ModelLoading {

    /**
     * Returns once the model is in memory, within the time of the request.
     *
     * @throws GatewayFailure TIMEOUT when the load outlasts the request, or the failure of the load
     * @throws InterruptedException when the caller is cancelled
     */
    void await(ModelLoad load) throws InterruptedException;
}
