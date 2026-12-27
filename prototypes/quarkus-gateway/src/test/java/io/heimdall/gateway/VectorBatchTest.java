package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.GatewayFailure;
import io.heimdall.gateway.domain.GatewayFailure.Code;
import io.heimdall.gateway.domain.VectorBatch;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class VectorBatchTest {

    private static final List<Double> A = List.of(0.6, 0.8, 0.0);
    private static final List<Double> B = List.of(0.0, 0.6, 0.8);

    /** Refused whether or not a profile declares the dimension of its first vector. */
    private static void refuses(List<List<Double>> vectors, int expected) {
        refuses(vectors, expected, OptionalInt.empty());
        refuses(vectors, expected, OptionalInt.of(A.size()));
    }

    private static void refuses(List<List<Double>> vectors, int expected, OptionalInt declared) {
        GatewayFailure failure = assertThrows(GatewayFailure.class, () -> VectorBatch.checked(vectors, expected, declared));
        assertEquals(Code.BAD_RESPONSE, failure.code());
    }

    @Test
    void VEC_10_S1_S2_acceptsTheDeclaredDimensionOnly() {
        assertEquals(3, VectorBatch.checked(List.of(A, B), 2, OptionalInt.of(3)).dimension());
        List<Double> longer = List.of(0.5, 0.5, 0.5, 0.5);
        refuses(List.of(longer, longer), 2, OptionalInt.of(3));
        refuses(List.of(List.of(0.6, 0.8)), 1, OptionalInt.of(3));
        // Without a declared dimension, the one of the engine is taken (VEC-10-S3).
        assertEquals(4, VectorBatch.checked(List.of(longer, longer), 2, OptionalInt.empty()).dimension());
    }

    @Test
    void VEC_11_S4_aProfileDeclaresAtLeastOneDimension() {
        assertEquals(1, TestProfiles.embedding(1, null).dimension());
        assertThrows(IllegalArgumentException.class, () -> TestProfiles.embedding(0, null));
    }

    @Test
    void acceptsOneUnitVectorPerTextOfTheSameDimension() {
        VectorBatch batch = VectorBatch.checked(List.of(A, B, A), 3, OptionalInt.empty());
        assertEquals(3, batch.dimension());
        assertEquals(List.of(A, B, A), batch.vectors());
    }

    @Test
    void acceptsTheRoundingOfAnEngine() {
        assertEquals(1, VectorBatch.checked(List.of(List.of(0.6000004, 0.7999996, 0.0)), 1, OptionalInt.empty()).vectors().size());
    }

    @Test
    void refusesAMissingOrSurplusVector() {
        refuses(List.of(A), 2);
        refuses(List.of(A, B, A), 2);
        refuses(List.of(), 1);
        refuses(null, 1);
    }

    @Test
    void refusesAnEmptyVectorOrADimensionThatChanges() {
        refuses(List.of(List.of()), 1);
        refuses(List.of(A, List.of(0.6, 0.8)), 2);
        refuses(List.of(A, List.of(0.5, 0.5, 0.5, 0.5)), 2);
    }

    @Test
    void refusesANonFiniteOrAbsentValue() {
        refuses(List.of(List.of(Double.POSITIVE_INFINITY, 0.0, 0.0)), 1);
        refuses(List.of(List.of(Double.NEGATIVE_INFINITY, 0.0, 0.0)), 1);
        refuses(List.of(List.of(Double.NaN, 0.0, 0.0)), 1);
        List<Double> hole = new ArrayList<>(A);
        hole.set(1, null);
        refuses(List.of(hole), 1);
        refuses(java.util.Arrays.asList(A, null), 2);
    }

    @Test
    void refusesAVectorThatIsNotOfUnitNorm() {
        refuses(List.of(List.of(1.2, 1.6, 0.0)), 1);
        refuses(List.of(List.of(0.0, 0.0, 0.0)), 1);
        refuses(List.of(List.of(0.3, 0.4, 0.0)), 1);
    }
}
