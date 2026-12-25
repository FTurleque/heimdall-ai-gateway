package io.heimdall.gateway.domain;

/**
 * Token the server declares for an application.
 *
 * @param key name of the setting that holds the token, the only trace a refusal gives of it
 * @param value the token itself, never printed
 * @param client application the token designates
 * @param rank place of the token among those of the application
 */
public record DeclaredToken(String key, String value, Client client, TokenRank rank) {

    /** Leaves the value out, so that no message nor log line holds it. */
    @Override
    public String toString() {
        return "DeclaredToken[key=" + key + ", client=" + client.alias() + ", rank=" + rank + "]";
    }
}
