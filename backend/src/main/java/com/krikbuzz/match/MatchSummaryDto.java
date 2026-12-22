package com.krikbuzz.match;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record MatchSummaryDto(
        String id,
        String title,
        String teamA,
        String teamB,
        String battingTeam,
        String status,
        int currentInnings,
        int totalOvers,
        Integer targetRuns,
        int lastSeq,
        int runs,
        int wickets,
        int legalBalls,
        String overs,
        double runRate
) {
    public static MatchSummaryDto from(MatchEntity m) {
        String overs = (m.getLegalBalls() / 6) + "." + (m.getLegalBalls() % 6);
        double runRate = m.getLegalBalls() == 0
                ? 0.0
                : BigDecimal.valueOf(m.getTotalRuns())
                        .divide(BigDecimal.valueOf(m.getLegalBalls() / 6.0), 2, RoundingMode.HALF_UP)
                        .doubleValue();
        return new MatchSummaryDto(
                m.getId(),
                m.getTitle(),
                m.getTeamA(),
                m.getTeamB(),
                m.getBattingTeam(),
                m.getStatus(),
                m.getCurrentInnings(),
                m.getTotalOvers(),
                m.getTargetRuns(),
                m.getLastSeq(),
                m.getTotalRuns(),
                m.getWickets(),
                m.getLegalBalls(),
                overs,
                runRate
        );
    }
}
