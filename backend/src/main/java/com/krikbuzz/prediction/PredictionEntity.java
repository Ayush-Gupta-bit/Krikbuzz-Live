package com.krikbuzz.prediction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "predictions",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_predictions_user_over",
                columnNames = {"match_id", "cycle", "user_id", "innings", "over_number"}
        )
)
public class PredictionEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "match_id", length = 64, nullable = false)
    private String matchId;

    @Column(nullable = false)
    private int cycle;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "user_name", length = 120, nullable = false)
    private String userName;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(length = 16, nullable = false)
    private String bucket;

    @Column(name = "actual_runs")
    private Integer actualRuns;

    @Column(name = "actual_bucket", length = 16)
    private String actualBucket;

    @Column(name = "points_awarded")
    private Integer pointsAwarded;

    @Column(length = 16, nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "scored_at")
    private Instant scoredAt;

    protected PredictionEntity() {
    }

    public PredictionEntity(
            String id,
            String matchId,
            int cycle,
            String userId,
            String userName,
            int innings,
            int overNumber,
            String bucket,
            Instant createdAt
    ) {
        this.id = id;
        this.matchId = matchId;
        this.cycle = cycle;
        this.userId = userId;
        this.userName = userName;
        this.innings = innings;
        this.overNumber = overNumber;
        this.bucket = bucket;
        this.status = "PENDING";
        this.createdAt = createdAt;
    }

    public void markScored(int actualRuns, String actualBucket, int pointsAwarded, Instant scoredAt) {
        this.actualRuns = actualRuns;
        this.actualBucket = actualBucket;
        this.pointsAwarded = pointsAwarded;
        this.status = "SCORED";
        this.scoredAt = scoredAt;
    }

    public String getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public int getCycle() {
        return cycle;
    }

    public String getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public int getInnings() {
        return innings;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public String getBucket() {
        return bucket;
    }

    public Integer getActualRuns() {
        return actualRuns;
    }

    public String getActualBucket() {
        return actualBucket;
    }

    public Integer getPointsAwarded() {
        return pointsAwarded;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getScoredAt() {
        return scoredAt;
    }
}
