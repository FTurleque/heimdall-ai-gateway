package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.heimdall.gateway.domain.SummaryFailure;
import io.heimdall.gateway.domain.SummaryFailure.Code;
import io.heimdall.gateway.domain.VectorBatch;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class VectorBatchTest {

    private static final List<Double> A = List.of(0.6, 0.8, 0.0);
    private static final List<Double> B = List.of(0.0, 0.6, 0.8);

    private static void refuses(List<List<Double>> vectors, int expected) {
        SummaryFailure failure = assertThrows(SummaryFailure.class, () -> VectorBatch.checked(vectors, expected));
        assertEquals(Code.BAD_RESPONSE, failure.code());
    }

    @Test
    void acceptsOneUnitVectorPerTextOfTheSameDimension() {
        VectorBatch batch = VectorBatch.checked(List.of(A, B, A), 3);
        assertEquals(3, batch.dimension());
        assertEquals(List.of(A, B, A), batch.vectors());
    }

    @Test
    void acceptsTheRoundingOfAnEngine() {
        assertEquals(1, VectorBatch.checked(List.of(List.of(0.6000004, 0.7999996, 0.0)), 1).vectors().size());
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
