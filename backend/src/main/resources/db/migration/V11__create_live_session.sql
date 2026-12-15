-- A live session: the table is "at the table" together, chatting and rolling.
-- It belongs to a session log entry; at most one is running per campaign.
CREATE TABLE live_session (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    game_session_id BIGINT NOT NULL,

    started_by BIGINT,

    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Null while the session is running.
    ended_at TIMESTAMP,


    CONSTRAINT fk_live_session_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_live_session_game_session
        FOREIGN KEY (game_session_id)
        REFERENCES game_session(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_live_session_started_by
        FOREIGN KEY (started_by)
        REFERENCES app_user(id)
        ON DELETE SET NULL
);

CREATE UNIQUE INDEX uq_live_session_running ON live_session (campaign_id) WHERE ended_at IS NULL;
CREATE INDEX idx_live_session_game_session ON live_session (game_session_id);


-- Chat lines, dice rolls and notes posted during a live session.
-- audience: TABLE = every member; GM = the owner, DMs and the author; AUTHOR = the author only
-- (private notes: not even the DM can read them).
CREATE TABLE live_message (
    id BIGSERIAL PRIMARY KEY,

    live_session_id BIGINT NOT NULL,

    author_id BIGINT,

    kind VARCHAR(20) NOT NULL,

    audience VARCHAR(20) NOT NULL,

    text TEXT,

    roll_expression VARCHAR(100),

    roll_total INTEGER,

    roll_breakdown TEXT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_live_message_session
        FOREIGN KEY (live_session_id)
        REFERENCES live_session(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_live_message_author
        FOREIGN KEY (author_id)
        REFERENCES app_user(id)
        ON DELETE SET NULL,

    CONSTRAINT ck_live_message_kind
        CHECK (kind IN ('CHAT', 'ROLL', 'PRIVATE_NOTE', 'PUBLIC_NOTE', 'DM_NOTE', 'SYSTEM')),

    CONSTRAINT ck_live_message_audience
        CHECK (audience IN ('TABLE', 'GM', 'AUTHOR'))
);

CREATE INDEX idx_live_message_session ON live_message (live_session_id, id);
