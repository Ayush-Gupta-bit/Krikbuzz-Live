package com.krikbuzz.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "innings_summaries",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_summaries_match_cycle_innings",
                columnNames = {"match_id", "cycle", "innings"}
        )
)
public class InningsSummaryEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "match_id", length = 64, nullable = false)
    private String matchId;

    @Column(nullable = false)
    private int cycle;

    @Column(nullable = false)
    private int innings;

    @Column(name = "highlights_json", columnDefinition = "TEXT", nullable = false)
    private String highlightsJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InningsSummaryEntity() {
    }

    public InningsSummaryEntity(
            String id,
            String matchId,
            int cycle,
            int innings,
            String highlightsJson,
            Instant createdAt
    ) {
        this.id = id;
        this.matchId = matchId;
        this.cycle = cycle;
        this.innings = innings;
        this.highlightsJson = highlightsJson;
        this.createdAt = createdAt;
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

    public int getInnings() {
        return innings;
    }

    public String getHighlightsJson() {
        return highlightsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
