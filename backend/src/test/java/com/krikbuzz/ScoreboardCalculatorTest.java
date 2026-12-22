package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.krikbuzz.match.ExtraType;
import com.krikbuzz.match.ScoreboardCalculator;
import org.junit.jupiter.api.Test;

class ScoreboardCalculatorTest {

    @Test
    void formatsOversUsingLegalBallsOnly() {
        assertEquals("0.0", ScoreboardCalculator.formatOvers(0));
        assertEquals("0.1", ScoreboardCalculator.formatOvers(1));
        assertEquals("0.5", ScoreboardCalculator.formatOvers(5));
        assertEquals("1.0", ScoreboardCalculator.formatOvers(6));
        assertEquals("2.3", ScoreboardCalculator.formatOvers(15));
    }

    @Test
    void calculatesRunRateSafely() {
        assertEquals(0.0, ScoreboardCalculator.calculateRunRate(0, 0));
        assertEquals(0.0, ScoreboardCalculator.calculateRunRate(5, 0)); // wide/no-ball before first legal ball
        assertEquals(12.0, ScoreboardCalculator.calculateRunRate(6, 3));
        assertEquals(9.85, ScoreboardCalculator.calculateRunRate(64, 39));
        assertEquals(7.5, ScoreboardCalculator.calculateRunRate(15, 12));
    }

    @Test
    void detectsOverCompletionAndBallSlotsCorrectly() {
        assertEquals(1, ScoreboardCalculator.overNumberForDelivery(0));
        assertEquals(1, ScoreboardCalculator.overNumberForDelivery(5));
        assertEquals(2, ScoreboardCalculator.overNumberForDelivery(6));

        // Legal deliveries 1..6
        assertEquals(1, ScoreboardCalculator.ballInOver(0, 1, true));
        assertEquals(6, ScoreboardCalculator.ballInOver(5, 6, true));
        // Wide before 3rd legal ball stays at slot 3
        assertEquals(3, ScoreboardCalculator.ballInOver(2, 2, false));

        assertFalse(ScoreboardCalculator.isOverCompleted(5, true));
        assertTrue(ScoreboardCalculator.isOverCompleted(6, true));
        // Wide after 6 legal balls must NOT re-trigger over completion
        assertFalse(ScoreboardCalculator.isOverCompleted(6, false));
    }

    @Test
    void rotatesStrikeCorrectlyForExtrasAndRuns() {
        assertTrue(ScoreboardCalculator.shouldSwapStrikeForRuns(1, 0, ExtraType.NONE));
        assertFalse(ScoreboardCalculator.shouldSwapStrikeForRuns(2, 0, ExtraType.NONE));
        assertTrue(ScoreboardCalculator.shouldSwapStrikeForRuns(0, 1, ExtraType.BYE));
        assertTrue(ScoreboardCalculator.shouldSwapStrikeForRuns(0, 1, ExtraType.LEG_BYE));
        assertFalse(ScoreboardCalculator.shouldSwapStrikeForRuns(0, 1, ExtraType.WIDE));
        assertTrue(ScoreboardCalculator.shouldSwapStrikeForRuns(0, 2, ExtraType.WIDE));
        assertFalse(ScoreboardCalculator.shouldSwapStrikeForRuns(0, 1, ExtraType.NO_BALL));
        assertTrue(ScoreboardCalculator.shouldSwapStrikeForRuns(1, 1, ExtraType.NO_BALL));
    }
}
