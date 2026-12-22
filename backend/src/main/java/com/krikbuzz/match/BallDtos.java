package com.krikbuzz.match;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;

public final class BallDtos {

    private BallDtos() {
    }

    public record ScoreboardSnapshot(
            int runs,
            int wickets,
            String overs,
            int legalBalls,
            double runRate,
            String battingTeam,
            int innings,
            Integer targetRuns,
            String status
    ) {
    }

    public record BallDto(
            String type,
            String matchId,
            int seq,
            int cycle,
            int innings,
            int over,
            int ballInOver,
            int runs,
            int runsBatter,
            int runsExtras,
            ExtraType extraType,
            boolean isLegal,
            boolean isWicket,
            String wicketType,
            String dismissedPlayer,
            String batter,
            String bowler,
            String commentary,
            ScoreboardSnapshot scoreboard,
            Instant timestamp
    ) {
        public static BallDto from(BallEntity b, String battingTeam, Integer targetRuns, String status) {
            return new BallDto(
                    "ball",
                    b.getMatchId(),
                    b.getSeq(),
                    b.getCycle(),
                    b.getInnings(),
                    b.getOverNumber(),
                    b.getBallInOver(),
                    b.getRunsBatter() + b.getRunsExtras(),
                    b.getRunsBatter(),
                    b.getRunsExtras(),
                    b.getExtraType(),
                    b.isLegal(),
                    b.isWicket(),
                    b.getWicketType(),
                    b.getDismissedPlayer(),
                    b.getBatter(),
                    b.getBowler(),
                    b.getCommentary(),
                    new ScoreboardSnapshot(
                            b.getTotalRunsAfter(),
                            b.getWicketsAfter(),
                            b.getOversAfter(),
                            b.getLegalBallsAfter(),
                            b.getRunRateAfter(),
                            battingTeam,
                            b.getInnings(),
                            targetRuns,
                            status
                    ),
                    b.getCreatedAt()
            );
        }
    }

    public record BallsResponse(List<BallDto> balls) {
    }

    public record SimulateRequest(
            @Min(value = 1, message = "count must be at least 1")
            @Max(value = 30, message = "count must be at most 30")
            Integer count,
            String outcome
    ) {
        public int resolvedCount() {
            return count == null ? 1 : count;
        }
    }

    public record SimulateResponse(
            List<BallDto> balls,
            MatchSummaryDto match
    ) {
    }
}
