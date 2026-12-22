package com.krikbuzz.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "matches")
public class MatchEntity {

    @Id
    @Column(length = 64, nullable = false)
    private String id;

    @Column(length = 160, nullable = false)
    private String title;

    @Column(name = "team_a", length = 32, nullable = false)
    private String teamA;

    @Column(name = "team_b", length = 32, nullable = false)
    private String teamB;

    @Column(name = "batting_team", length = 32, nullable = false)
    private String battingTeam;

    @Column(length = 24, nullable = false)
    private String status;

    @Column(name = "current_innings", nullable = false)
    private int currentInnings;

    @Column(name = "total_overs", nullable = false)
    private int totalOvers;

    @Column(name = "target_runs")
    private Integer targetRuns;

    @Column(name = "last_seq", nullable = false)
    private int lastSeq;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(nullable = false)
    private int wickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MatchEntity() {
    }

    public MatchEntity(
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
            int totalRuns,
            int wickets,
            int legalBalls,
            Instant createdAt
    ) {
        this.id = id;
        this.title = title;
        this.teamA = teamA;
        this.teamB = teamB;
        this.battingTeam = battingTeam;
        this.status = status;
        this.currentInnings = currentInnings;
        this.totalOvers = totalOvers;
        this.targetRuns = targetRuns;
        this.lastSeq = lastSeq;
        this.totalRuns = totalRuns;
        this.wickets = wickets;
        this.legalBalls = legalBalls;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getTeamA() {
        return teamA;
    }

    public String getTeamB() {
        return teamB;
    }

    public String getBattingTeam() {
        return battingTeam;
    }

    public String getStatus() {
        return status;
    }

    public int getCurrentInnings() {
        return currentInnings;
    }

    public int getTotalOvers() {
        return totalOvers;
    }

    public Integer getTargetRuns() {
        return targetRuns;
    }

    public int getLastSeq() {
        return lastSeq;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public int getWickets() {
        return wickets;
    }

    public int getLegalBalls() {
        return legalBalls;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
