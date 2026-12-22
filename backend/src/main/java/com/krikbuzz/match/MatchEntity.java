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

    @Column(nullable = false)
    private int cycle;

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

    @Column(length = 64)
    private String striker;

    @Column(name = "non_striker", length = 64)
    private String nonStriker;

    @Column(name = "current_bowler", length = 64)
    private String currentBowler;

    @Column(name = "batting_order_idx", nullable = false)
    private int battingOrderIdx;

    @Column(name = "bowler_idx", nullable = false)
    private int bowlerIdx;

    @Column(name = "match_result", length = 160)
    private String matchResult;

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
        this.cycle = 1;
        this.currentInnings = currentInnings;
        this.totalOvers = totalOvers;
        this.targetRuns = targetRuns;
        this.lastSeq = lastSeq;
        this.totalRuns = totalRuns;
        this.wickets = wickets;
        this.legalBalls = legalBalls;
        this.createdAt = createdAt;
        initLineupForBattingTeam(battingTeam);
    }

    public void initLineupForBattingTeam(String team) {
        String bowlingTeam = team.equalsIgnoreCase(teamA) ? teamB : teamA;
        var batters = Lineups.battersFor(team);
        var bowlers = Lineups.bowlersFor(bowlingTeam);
        this.striker = batters.get(0);
        this.nonStriker = batters.get(1);
        this.battingOrderIdx = 2;
        this.currentBowler = bowlers.get(0);
        this.bowlerIdx = 0;
    }

    public String bowlingTeam() {
        return battingTeam.equalsIgnoreCase(teamA) ? teamB : teamA;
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

    public void setBattingTeam(String battingTeam) {
        this.battingTeam = battingTeam;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getCycle() {
        return cycle;
    }

    public void setCycle(int cycle) {
        this.cycle = cycle;
    }

    public int getCurrentInnings() {
        return currentInnings;
    }

    public void setCurrentInnings(int currentInnings) {
        this.currentInnings = currentInnings;
    }

    public int getTotalOvers() {
        return totalOvers;
    }

    public Integer getTargetRuns() {
        return targetRuns;
    }

    public void setTargetRuns(Integer targetRuns) {
        this.targetRuns = targetRuns;
    }

    public int getLastSeq() {
        return lastSeq;
    }

    public void setLastSeq(int lastSeq) {
        this.lastSeq = lastSeq;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public void setTotalRuns(int totalRuns) {
        this.totalRuns = totalRuns;
    }

    public int getWickets() {
        return wickets;
    }

    public void setWickets(int wickets) {
        this.wickets = wickets;
    }

    public int getLegalBalls() {
        return legalBalls;
    }

    public void setLegalBalls(int legalBalls) {
        this.legalBalls = legalBalls;
    }

    public String getStriker() {
        return striker;
    }

    public void setStriker(String striker) {
        this.striker = striker;
    }

    public String getNonStriker() {
        return nonStriker;
    }

    public void setNonStriker(String nonStriker) {
        this.nonStriker = nonStriker;
    }

    public String getCurrentBowler() {
        return currentBowler;
    }

    public void setCurrentBowler(String currentBowler) {
        this.currentBowler = currentBowler;
    }

    public int getBattingOrderIdx() {
        return battingOrderIdx;
    }

    public void setBattingOrderIdx(int battingOrderIdx) {
        this.battingOrderIdx = battingOrderIdx;
    }

    public int getBowlerIdx() {
        return bowlerIdx;
    }

    public void setBowlerIdx(int bowlerIdx) {
        this.bowlerIdx = bowlerIdx;
    }

    public String getMatchResult() {
        return matchResult;
    }

    public void setMatchResult(String matchResult) {
        this.matchResult = matchResult;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
