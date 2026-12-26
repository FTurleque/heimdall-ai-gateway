package io.heimdall.client;

import java.util.List;
import java.util.UUID;

/** One vector per text, in the order of the texts, all in the space of the signature. */
public final class Vectors {

    private final UUID requestId;
    private final VectorSignature signature;
    private final List<double[]> values;

    Vectors(UUID requestId, VectorSignature signature, List<double[]> values) {
        this.requestId = requestId;
        this.signature = signature;
        this.values = List.copyOf(values);
    }

    public UUID requestId() {
        return requestId;
    }

    /** Signature to store with an index, and to expect from then on. */
    public VectorSignature signature() {
        return signature;
    }

    public int size() {
        return values.size();
    }

    /** Copy of the vector of the text at that position, from zero. */
    public double[] get(int index) {
        return values.get(index).clone();
    }

    @Override
    public String toString() {
        return "Vectors[requestId=" + requestId + ", signature=" + signature.id() + ", size=" + size() + "]";
    }
}
