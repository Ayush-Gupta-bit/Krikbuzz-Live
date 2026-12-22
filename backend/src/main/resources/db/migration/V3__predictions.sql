CREATE TABLE predictions (
    id             VARCHAR(36) PRIMARY KEY,
    match_id       VARCHAR(64) NOT NULL,
    cycle          INT NOT NULL DEFAULT 1,
    user_id        VARCHAR(36) NOT NULL,
    user_name      VARCHAR(120) NOT NULL,
    innings        INT NOT NULL,
    over_number    INT NOT NULL,
    bucket         VARCHAR(16) NOT NULL,
    actual_runs    INT,
    actual_bucket  VARCHAR(16),
    points_awarded INT,
    status         VARCHAR(16) NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    scored_at      TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_predictions_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_predictions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_predictions_user_over UNIQUE (match_id, cycle, user_id, innings, over_number)
);

CREATE INDEX idx_predictions_lookup ON predictions (match_id, cycle, innings, over_number, status);
CREATE INDEX idx_predictions_match_user ON predictions (match_id, cycle, user_id);
