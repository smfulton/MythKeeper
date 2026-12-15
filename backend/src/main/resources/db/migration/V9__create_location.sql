CREATE TABLE location (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    -- Null for a top-level location. The service moves children up a level
    -- before deleting their parent; SET NULL is only a safety net.
    parent_id BIGINT,

    name VARCHAR(100) NOT NULL,

    type VARCHAR(20) NOT NULL DEFAULT 'OTHER',

    description TEXT,

    gm_notes TEXT,

    visibility VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',

    created_by BIGINT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_location_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_location_parent
        FOREIGN KEY (parent_id)
        REFERENCES location(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_location_created_by
        FOREIGN KEY (created_by)
        REFERENCES app_user(id)
        ON DELETE SET NULL,

    CONSTRAINT ck_location_not_own_parent
        CHECK (parent_id IS NULL OR parent_id <> id),

    CONSTRAINT ck_location_type
        CHECK (type IN ('REGION', 'SETTLEMENT', 'DUNGEON', 'BUILDING', 'WILDERNESS', 'LANDMARK', 'OTHER')),

    CONSTRAINT ck_location_visibility
        CHECK (visibility IN ('PUBLIC', 'GM_ONLY'))
);

CREATE INDEX idx_location_campaign ON location (campaign_id);
CREATE INDEX idx_location_parent ON location (parent_id);

-- Where an NPC can be found. Deleting the location just clears the link.
ALTER TABLE npc
    ADD COLUMN location_id BIGINT,
    ADD CONSTRAINT fk_npc_location
        FOREIGN KEY (location_id)
        REFERENCES location(id)
        ON DELETE SET NULL;

CREATE INDEX idx_npc_location ON npc (location_id);
