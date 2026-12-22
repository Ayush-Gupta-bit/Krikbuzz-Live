CREATE TABLE innings_summaries (
    id              VARCHAR(36) PRIMARY KEY,
    match_id        VARCHAR(64) NOT NULL,
    cycle           INT NOT NULL DEFAULT 1,
    innings         INT NOT NULL,
    highlights_json TEXT NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_summaries_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT uq_summaries_match_cycle_innings UNIQUE (match_id, cycle, innings)
);

CREATE INDEX idx_summaries_match_cycle ON innings_summaries (match_id, cycle);
