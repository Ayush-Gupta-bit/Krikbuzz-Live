package com.krikbuzz.match;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class ScoreboardCalculator {

    private ScoreboardCalculator() {
    }

    public static String formatOvers(int legalBalls) {
        if (legalBalls < 0) {
            throw new IllegalArgumentException("legalBalls cannot be negative");
        }
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double calculateRunRate(int totalRuns, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(totalRuns)
                .multiply(BigDecimal.valueOf(6))
                .divide(BigDecimal.valueOf(legalBalls), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /**
     * 1-based over number for the delivery bowled when currentLegalBalls have already been completed.
     * E.g. 0..5 -> over 1, 6..11 -> over 2.
     */
    public static int overNumberForDelivery(int currentLegalBalls) {
        return (currentLegalBalls / 6) + 1;
    }

    /**
     * 1..6 slot within the over. Legal deliveries return the completed slot (1..6).
     * Wides/no-balls return the current slot awaiting a legal ball (1..6).
     */
    public static int ballInOver(int legalBallsBefore, int legalBallsAfter, boolean isLegal) {
        if (isLegal) {
            return ((legalBallsAfter - 1) % 6) + 1;
        }
        return (legalBallsBefore % 6) + 1;
    }

    public static boolean isOverCompleted(int legalBallsAfter, boolean isLegal) {
        return isLegal && legalBallsAfter > 0 && legalBallsAfter % 6 == 0;
    }

    public static boolean shouldSwapStrikeForRuns(int runsBatter, int runsExtras, ExtraType extraType) {
        int runningRuns = switch (extraType) {
            case NONE -> runsBatter;
            case BYE, LEG_BYE -> runsExtras;
            // For no-ball, batter runs (plus running) rotate strike; penalty 1 does not.
            case NO_BALL -> runsBatter;
            // For wide, extra runs beyond the 1 penalty rotate strike (e.g. wide + 1 run = 2 total extras).
            case WIDE -> Math.max(0, runsExtras - 1);
        };
        return runningRuns % 2 == 1;
    }
}
