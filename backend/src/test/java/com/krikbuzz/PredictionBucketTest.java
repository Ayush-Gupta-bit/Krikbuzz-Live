package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.krikbuzz.common.ApiException;
import com.krikbuzz.prediction.PredictionBucket;
import org.junit.jupiter.api.Test;

class PredictionBucketTest {

    @Test
    void mapsRunsToExactBuckets() {
        assertEquals(PredictionBucket.LOW, PredictionBucket.forRuns(0));
        assertEquals(PredictionBucket.LOW, PredictionBucket.forRuns(5));
        assertEquals(PredictionBucket.MEDIUM, PredictionBucket.forRuns(6));
        assertEquals(PredictionBucket.MEDIUM, PredictionBucket.forRuns(10));
        assertEquals(PredictionBucket.HIGH, PredictionBucket.forRuns(11));
        assertEquals(PredictionBucket.HIGH, PredictionBucket.forRuns(24));
    }

    @Test
    void scoresExactAdjacentAndOppositeBuckets() {
        // Exact -> 10
        assertEquals(10, PredictionBucket.score(PredictionBucket.LOW, PredictionBucket.LOW));
        assertEquals(10, PredictionBucket.score(PredictionBucket.MEDIUM, PredictionBucket.MEDIUM));
        assertEquals(10, PredictionBucket.score(PredictionBucket.HIGH, PredictionBucket.HIGH));

        // Adjacent -> 3
        assertEquals(3, PredictionBucket.score(PredictionBucket.LOW, PredictionBucket.MEDIUM));
        assertEquals(3, PredictionBucket.score(PredictionBucket.MEDIUM, PredictionBucket.LOW));
        assertEquals(3, PredictionBucket.score(PredictionBucket.MEDIUM, PredictionBucket.HIGH));
        assertEquals(3, PredictionBucket.score(PredictionBucket.HIGH, PredictionBucket.MEDIUM));

        // Opposite (0-5 vs 11+) -> 0
        assertEquals(0, PredictionBucket.score(PredictionBucket.LOW, PredictionBucket.HIGH));
        assertEquals(0, PredictionBucket.score(PredictionBucket.HIGH, PredictionBucket.LOW));
    }

    @Test
    void parsesWireValuesAndRejectsInvalid() {
        assertEquals(PredictionBucket.LOW, PredictionBucket.fromWireValue("0-5"));
        assertEquals(PredictionBucket.MEDIUM, PredictionBucket.fromWireValue("6-10"));
        assertEquals(PredictionBucket.HIGH, PredictionBucket.fromWireValue("11+"));
        assertThrows(ApiException.class, () -> PredictionBucket.fromWireValue("12-20"));
        assertThrows(ApiException.class, () -> PredictionBucket.fromWireValue(""));
    }
}
