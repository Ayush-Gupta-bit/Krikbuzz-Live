package com.krikbuzz.match;

public record MatchSummaryDto(
        String id,
        String title,
        String teamA,
        String teamB,
        String battingTeam,
        String status,
        int cycle,
        int currentInnings,
        int totalOvers,
        Integer targetRuns,
        int lastSeq,
        int runs,
        int wickets,
        int legalBalls,
        String overs,
        double runRate,
        String striker,
        String nonStriker,
        String currentBowler,
        String matchResult
) {
    public static MatchSummaryDto from(MatchEntity m) {
        return new MatchSummaryDto(
                m.getId(),
                m.getTitle(),
                m.getTeamA(),
                m.getTeamB(),
                m.getBattingTeam(),
                m.getStatus(),
                m.getCycle(),
                m.getCurrentInnings(),
                m.getTotalOvers(),
                m.getTargetRuns(),
                m.getLastSeq(),
                m.getTotalRuns(),
                m.getWickets(),
                m.getLegalBalls(),
                ScoreboardCalculator.formatOvers(m.getLegalBalls()),
                ScoreboardCalculator.calculateRunRate(m.getTotalRuns(), m.getLegalBalls()),
                m.getStriker(),
                m.getNonStriker(),
                m.getCurrentBowler(),
                m.getMatchResult()
        );
    }
}
