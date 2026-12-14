package io.heimdall.gateway.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Resolves a client from its token. An empty policy authorises nobody. */
public final class ClientPolicy {

    private record Entry(byte[] tokenDigest, Client client) {
    }

    private final List<Entry> entries = new ArrayList<>();

    /** @param clientsByToken one distinct, non-blank token per client */
    public ClientPolicy(Map<String, Client> clientsByToken) {
        clientsByToken.forEach((token, client) -> {
            if (token.isBlank()) {
                throw new IllegalArgumentException("Blank token for client " + client.alias());
            }
            entries.add(new Entry(digest(token), client));
        });
    }

    /** Returns the client allowed to run the operation, or fails before any inference. */
    public Client authorize(String token, String operation) {
        if (token == null || token.isBlank()) {
            throw new SummaryFailure(SummaryFailure.Code.UNAUTHENTICATED);
        }
        byte[] candidate = digest(token);
        Client known = null;
        for (Entry entry : entries) {
            if (MessageDigest.isEqual(entry.tokenDigest(), candidate)) {
                known = entry.client();
            }
        }
        if (known == null) {
            throw new SummaryFailure(SummaryFailure.Code.UNAUTHENTICATED);
        }
        if (!known.mayRun(operation)) {
            throw new SummaryFailure(SummaryFailure.Code.FORBIDDEN);
        }
        return known;
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }
}
