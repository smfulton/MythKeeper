-- Map images for the live tabletop. The file itself lives in storage (StorageService) under storage_key.
CREATE TABLE campaign_map (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    name VARCHAR(100) NOT NULL,

    storage_key VARCHAR(200) NOT NULL UNIQUE,

    content_type VARCHAR(30) NOT NULL,

    size_bytes BIGINT NOT NULL,

    width INTEGER NOT NULL,

    height INTEGER NOT NULL,

    -- Optional: the place this map shows.
    location_id BIGINT,

    created_by BIGINT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_campaign_map_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_campaign_map_location
        FOREIGN KEY (location_id)
        REFERENCES location(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_campaign_map_created_by
        FOREIGN KEY (created_by)
        REFERENCES app_user(id)
        ON DELETE SET NULL,

    CONSTRAINT ck_campaign_map_size CHECK (width > 0 AND height > 0 AND size_bytes > 0)
);

CREATE INDEX idx_campaign_map_campaign ON campaign_map (campaign_id);
