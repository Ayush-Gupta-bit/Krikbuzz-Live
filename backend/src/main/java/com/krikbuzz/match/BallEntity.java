package com.krikbuzz.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "balls",
        uniqueConstraints = @UniqueConstraint(name = "uq_balls_match_seq", columnNames = {"match_id", "seq"})
)
public class BallEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", length = 64, nullable = false)
    private String matchId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false)
    private int cycle;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_in_over", nullable = false)
    private int ballInOver;

    @Column(length = 64, nullable = false)
    private String batter;

    @Column(length = 64, nullable = false)
    private String bowler;

    @Column(name = "runs_batter", nullable = false)
    private int runsBatter;

    @Column(name = "runs_extras", nullable = false)
    private int runsExtras;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", length = 16, nullable = false)
    private ExtraType extraType;

    @Column(name = "is_legal", nullable = false)
    private boolean legal;

    @Column(name = "is_wicket", nullable = false)
    private boolean wicket;

    @Column(name = "wicket_type", length = 32)
    private String wicketType;

    @Column(name = "dismissed_player", length = 64)
    private String dismissedPlayer;

    @Column(name = "total_runs_after", nullable = false)
    private int totalRunsAfter;

    @Column(name = "wickets_after", nullable = false)
    private int wicketsAfter;

    @Column(name = "legal_balls_after", nullable = false)
    private int legalBallsAfter;

    @Column(name = "overs_after", length = 16, nullable = false)
    private String oversAfter;

    @Column(name = "run_rate_after", nullable = false)
    private double runRateAfter;

    @Column(columnDefinition = "TEXT")
    private String commentary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BallEntity() {
    }

    public BallEntity(
            String matchId,
            int seq,
            int cycle,
            int innings,
            int overNumber,
            int ballInOver,
            String batter,
            String bowler,
            int runsBatter,
            int runsExtras,
            ExtraType extraType,
            boolean legal,
            boolean wicket,
            String wicketType,
            String dismissedPlayer,
            int totalRunsAfter,
            int wicketsAfter,
            int legalBallsAfter,
            String oversAfter,
            double runRateAfter,
            String commentary,
            Instant createdAt
    ) {
        this.matchId = matchId;
        this.seq = seq;
        this.cycle = cycle;
        this.innings = innings;
        this.overNumber = overNumber;
        this.ballInOver = ballInOver;
        this.batter = batter;
        this.bowler = bowler;
        this.runsBatter = runsBatter;
        this.runsExtras = runsExtras;
        this.extraType = extraType;
        this.legal = legal;
        this.wicket = wicket;
        this.wicketType = wicketType;
        this.dismissedPlayer = dismissedPlayer;
        this.totalRunsAfter = totalRunsAfter;
        this.wicketsAfter = wicketsAfter;
        this.legalBallsAfter = legalBallsAfter;
        this.oversAfter = oversAfter;
        this.runRateAfter = runRateAfter;
        this.commentary = commentary;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public int getSeq() {
        return seq;
    }

    public int getCycle() {
        return cycle;
    }

    public int getInnings() {
        return innings;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public int getBallInOver() {
        return ballInOver;
    }

    public String getBatter() {
        return batter;
    }

    public String getBowler() {
        return bowler;
    }

    public int getRunsBatter() {
        return runsBatter;
    }

    public int getRunsExtras() {
        return runsExtras;
    }

    public ExtraType getExtraType() {
        return extraType;
    }

    public boolean isLegal() {
        return legal;
    }

    public boolean isWicket() {
        return wicket;
    }

    public String getWicketType() {
        return wicketType;
    }

    public String getDismissedPlayer() {
        return dismissedPlayer;
    }

    public int getTotalRunsAfter() {
        return totalRunsAfter;
    }

    public int getWicketsAfter() {
        return wicketsAfter;
    }

    public int getLegalBallsAfter() {
        return legalBallsAfter;
    }

    public String getOversAfter() {
        return oversAfter;
    }

    public double getRunRateAfter() {
        return runRateAfter;
    }

    public String getCommentary() {
        return commentary;
    }

    public void setCommentary(String commentary) {
        this.commentary = commentary;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
