CREATE TABLE chat_messages (
    id         VARCHAR(36) PRIMARY KEY,
    match_id   VARCHAR(64) NOT NULL,
    user_id    VARCHAR(36) NOT NULL,
    user_name  VARCHAR(120) NOT NULL,
    text       VARCHAR(500) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_chat_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_chat_match_created ON chat_messages (match_id, created_at DESC);
