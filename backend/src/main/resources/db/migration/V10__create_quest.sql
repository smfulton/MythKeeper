CREATE TABLE quest (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    title VARCHAR(150) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    reward VARCHAR(255),

    description TEXT,

    gm_notes TEXT,

    visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',

    -- Who gave the quest and where it leads; cleared if that NPC or place is deleted.
    giver_npc_id BIGINT,

    location_id BIGINT,

    created_by BIGINT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_quest_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_quest_giver
        FOREIGN KEY (giver_npc_id)
        REFERENCES npc(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_quest_location
        FOREIGN KEY (location_id)
        REFERENCES location(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_quest_created_by
        FOREIGN KEY (created_by)
        REFERENCES app_user(id)
        ON DELETE SET NULL,

    CONSTRAINT ck_quest_status
        CHECK (status IN ('ACTIVE', 'COMPLETED', 'FAILED')),

    CONSTRAINT ck_quest_visibility
        CHECK (visibility IN ('PUBLIC', 'GM_ONLY'))
);

CREATE INDEX idx_quest_campaign ON quest (campaign_id);
CREATE INDEX idx_quest_giver ON quest (giver_npc_id);
CREATE INDEX idx_quest_location ON quest (location_id);
