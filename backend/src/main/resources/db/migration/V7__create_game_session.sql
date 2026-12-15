CREATE TABLE game_session (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    session_number INTEGER NOT NULL,

    title VARCHAR(150) NOT NULL,

    played_on DATE,

    summary TEXT,

    gm_notes TEXT,

    visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',

    created_by BIGINT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_game_session_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    -- Keep the session if its author's account is deleted.
    CONSTRAINT fk_game_session_created_by
        FOREIGN KEY (created_by)
        REFERENCES app_user(id)
        ON DELETE SET NULL,

    CONSTRAINT uq_game_session_number
        UNIQUE (campaign_id, session_number),

    CONSTRAINT ck_game_session_number
        CHECK (session_number > 0),

    CONSTRAINT ck_game_session_visibility
        CHECK (visibility IN ('PUBLIC', 'GM_ONLY'))
);
