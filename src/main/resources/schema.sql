CREATE TABLE IF NOT EXISTS user_sessions
(
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    client_uuid      TEXT NOT NULL,
    nickname         TEXT NOT NULL,
    start_time       TEXT NOT NULL,
    end_time         TEXT,
    duration_seconds INTEGER,
    last_channel     TEXT,
    country_code     TEXT
);

CREATE INDEX IF NOT EXISTS idx_uuid ON user_sessions (client_uuid);
CREATE INDEX IF NOT EXISTS idx_time ON user_sessions (start_time);
CREATE INDEX IF NOT EXISTS idx_channel ON user_sessions (last_channel);