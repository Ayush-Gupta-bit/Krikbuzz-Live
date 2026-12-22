package com.krikbuzz.prediction;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

public final class PredictionDtos {

    private PredictionDtos() {
    }

    public record CreatePredictionRequest(
            @NotNull(message = "innings is required")
            @Min(value = 1, message = "innings must be 1 or 2")
            Integer innings,

            @NotNull(message = "over is required")
            @Min(value = 1, message = "over must be >= 1")
            Integer over,

            @NotBlank(message = "bucket is required (0-5, 6-10, or 11+)")
            String bucket
    ) {
    }

    public record PredictionDto(
            String id,
            String matchId,
            int cycle,
            String userId,
            int innings,
            int over,
            String bucket,
            Integer actualRuns,
            String actualBucket,
            Integer pointsAwarded,
            String status,
            Instant createdAt,
            Instant scoredAt
    ) {
        public static PredictionDto from(PredictionEntity p) {
            return new PredictionDto(
                    p.getId(),
                    p.getMatchId(),
                    p.getCycle(),
                    p.getUserId(),
                    p.getInnings(),
                    p.getOverNumber(),
                    p.getBucket(),
                    p.getActualRuns(),
                    p.getActualBucket(),
                    p.getPointsAwarded(),
                    p.getStatus(),
                    p.getCreatedAt(),
                    p.getScoredAt()
            );
        }
    }

    public record PredictionsListResponse(List<PredictionDto> predictions) {
    }

    public record LeaderboardEntry(
            int rank,
            String userId,
            String name,
            int points,
            int exactHits,
            int adjacentHits,
            int scoredCount,
            int totalPredicted
    ) {
    }

    public record LeaderboardResponse(
            String matchId,
            int cycle,
            List<LeaderboardEntry> leaderboard
    ) {
    }

    public record LeaderboardWsEvent(
            String type,
            String matchId,
            int cycle,
            List<LeaderboardEntry> leaderboard
    ) {
        public static LeaderboardWsEvent of(LeaderboardResponse response) {
            return new LeaderboardWsEvent(
                    "leaderboard",
                    response.matchId(),
                    response.cycle(),
                    response.leaderboard()
            );
        }
    }
}
