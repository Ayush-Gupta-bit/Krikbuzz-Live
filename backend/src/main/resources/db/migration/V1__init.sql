CREATE TABLE users (
    id            VARCHAR(36) PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    name          VARCHAR(120) NOT NULL,
    role          VARCHAR(16) NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE matches (
    id              VARCHAR(64) PRIMARY KEY,
    title           VARCHAR(160) NOT NULL,
    team_a          VARCHAR(32) NOT NULL,
    team_b          VARCHAR(32) NOT NULL,
    batting_team    VARCHAR(32) NOT NULL,
    status          VARCHAR(24) NOT NULL,
    current_innings INT NOT NULL DEFAULT 1,
    total_overs     INT NOT NULL DEFAULT 20,
    target_runs     INT,
    last_seq        INT NOT NULL DEFAULT 0,
    total_runs      INT NOT NULL DEFAULT 0,
    wickets         INT NOT NULL DEFAULT 0,
    legal_balls     INT NOT NULL DEFAULT 0,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_users_email ON users (email);
CREATE INDEX idx_matches_status ON matches (status);
