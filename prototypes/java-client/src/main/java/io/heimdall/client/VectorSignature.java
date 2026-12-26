package io.heimdall.client;

/**
 * Identity of a vector space. Two vectors compare only when their signatures carry the same {@code id}; the other fields
 * describe the space to a reader.
 */
public record VectorSignature(String id, int format, String model, int dimension, String normalization, String preparation,
        String engine) {
}
