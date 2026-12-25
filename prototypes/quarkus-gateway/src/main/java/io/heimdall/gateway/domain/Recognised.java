package io.heimdall.gateway.domain;

/**
 * Application a token designates.
 *
 * @param client the same for each token of the application
 * @param rank which of its tokens it used
 */
public record Recognised(Client client, TokenRank rank) {
}
