package io.heimdall.gateway.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

/**
 * Resolves a client from its token, the current one or the next one while it is being replaced. An empty policy
 * authorises nobody. Only the digests of the tokens are kept.
 */
public final class ClientPolicy {

    /** Shortest token a client can hold, in characters (JET-05). Length is only a hint: a long token may still be guessable. */
    public static final int MIN_TOKEN_LENGTH = 32;

    private record Entry(String key, byte[] tokenDigest, Recognised recognised) {
    }

    private final List<Entry> entries = new ArrayList<>();

    /**
     * @param tokens one token per rank of each client at most, all distinct, in visible ASCII and of {@link #MIN_TOKEN_LENGTH}
     *         at least
     * @throws IllegalArgumentException for a token blank, holding another character, too short or declared twice; the message
     *         names the keys, never a token, a character or its position
     */
    public ClientPolicy(List<DeclaredToken> tokens) {
        for (DeclaredToken token : tokens) {
            if (token.value().isBlank()) {
                throw new IllegalArgumentException(token.key() + " is blank");
            }
            // Before the length: every character left is one unit long, and a longer token would not mend a wrong character.
            if (!token.value().chars().allMatch(ClientPolicy::isVisibleAscii)) {
                throw new IllegalArgumentException(token.key() + " holds a character that is not visible ASCII");
            }
            if (token.value().length() < MIN_TOKEN_LENGTH) {
                throw new IllegalArgumentException(token.key() + " holds less than " + MIN_TOKEN_LENGTH + " characters");
            }
            byte[] digest = digest(token.value());
            for (Entry entry : entries) {
                if (MessageDigest.isEqual(entry.tokenDigest(), digest)) {
                    throw new IllegalArgumentException(entry.key() + " and " + token.key() + " hold the same token");
                }
            }
            entries.add(new Entry(token.key(), digest, new Recognised(token.client(), token.rank())));
        }
    }

    /**
     * Returns the client allowed to run the operation and the rank of its token, or fails before any inference.
     *
     * @throws GatewayFailure UNAUTHENTICATED for an unknown token, FORBIDDEN with the recognised client for a missing right
     */
    public Recognised authorize(String token, String operation) {
        if (token == null || token.isBlank()) {
            throw new GatewayFailure(GatewayFailure.Code.UNAUTHENTICATED);
        }
        byte[] candidate = digest(token);
        Recognised known = null;
        // Every digest is compared, found or not: the duration tells nothing of the declared tokens.
        for (Entry entry : entries) {
            if (MessageDigest.isEqual(entry.tokenDigest(), candidate)) {
                known = entry.recognised();
            }
        }
        if (known == null) {
            throw new GatewayFailure(GatewayFailure.Code.UNAUTHENTICATED);
        }
        if (!known.client().mayRun(operation)) {
            throw new GatewayFailure(GatewayFailure.Code.FORBIDDEN, known);
        }
        return known;
    }

    /** Characters a header carries unchanged, and that an operator sees in the configuration (JET-06). */
    private static boolean isVisibleAscii(int character) {
        return character >= '!' && character <= '~';
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }
}
