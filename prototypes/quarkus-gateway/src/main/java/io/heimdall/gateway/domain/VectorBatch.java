package io.heimdall.gateway.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Vectors of a batch that passed every check: one per text, one dimension, finite values, unit norm.
 *
 * @param vectors vectors in the order of the texts
 * @param dimension common size of the vectors
 */
public record VectorBatch(List<List<Double>> vectors, int dimension) {

    /** Largest gap to 1 accepted for the norm of a vector: the rounding of an engine, not another normalisation. */
    private static final double NORM_TOLERANCE = 1e-3;

    public VectorBatch {
        vectors = Collections.unmodifiableList(new ArrayList<>(vectors.stream().map(List::copyOf).toList()));
    }

    /**
     * Checks the vectors an engine returned for {@code expectedCount} texts.
     *
     * @throws GatewayFailure BAD_RESPONSE when a vector is missing, in surplus, empty, of another size, not finite or not of unit norm
     */
    public static VectorBatch checked(List<List<Double>> vectors, int expectedCount) {
        if (vectors == null || vectors.size() != expectedCount || expectedCount < 1) {
            throw new GatewayFailure(GatewayFailure.Code.BAD_RESPONSE);
        }
        int dimension = vectors.get(0) == null ? 0 : vectors.get(0).size();
        for (List<Double> vector : vectors) {
            if (vector == null || dimension == 0 || vector.size() != dimension || !unitAndFinite(vector)) {
                throw new GatewayFailure(GatewayFailure.Code.BAD_RESPONSE);
            }
        }
        return new VectorBatch(vectors, dimension);
    }

    private static boolean unitAndFinite(List<Double> vector) {
        double squares = 0;
        for (Double value : vector) {
            if (value == null || !Double.isFinite(value)) {
                return false;
            }
            squares += value * value;
        }
        return Math.abs(Math.sqrt(squares) - 1) <= NORM_TOLERANCE;
    }
}
