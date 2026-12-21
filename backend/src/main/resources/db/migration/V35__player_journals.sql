-- A member's own journal entry: only theirs while private, read by the whole table once shared.
CREATE TABLE journal_entry (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    author_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    session_id BIGINT REFERENCES game_session (id) ON DELETE SET NULL,
    title VARCHAR(150) NOT NULL,
    body TEXT NOT NULL,
    shared BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_journal_entry_campaign ON journal_entry (campaign_id, created_at DESC);
CREATE INDEX idx_journal_entry_author ON journal_entry (author_id);
CREATE INDEX idx_journal_entry_session ON journal_entry (session_id);
