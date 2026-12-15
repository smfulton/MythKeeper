CREATE TABLE npc (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    name VARCHAR(100) NOT NULL,

    title VARCHAR(150),

    status VARCHAR(20) NOT NULL DEFAULT 'ALIVE',

    description TEXT,

    gm_notes TEXT,

    visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',

    created_by BIGINT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_npc_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    -- Keep the NPC if its author's account is deleted.
    CONSTRAINT fk_npc_created_by
        FOREIGN KEY (created_by)
        REFERENCES app_user(id)
        ON DELETE SET NULL,

    CONSTRAINT ck_npc_status
        CHECK (status IN ('ALIVE', 'DEAD', 'UNKNOWN')),

    CONSTRAINT ck_npc_visibility
        CHECK (visibility IN ('PUBLIC', 'GM_ONLY'))
);

CREATE INDEX idx_npc_campaign ON npc (campaign_id);
