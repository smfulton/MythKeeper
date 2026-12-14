CREATE TABLE campaign (
    id BIGSERIAL PRIMARY KEY,

    name VARCHAR(255) NOT NULL,

    description TEXT,

    system VARCHAR(100),

    owner_id BIGINT NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_campaign_owner
        FOREIGN KEY (owner_id)
        REFERENCES app_user(id)
        ON DELETE Restrict
);

CREATE INDEX idx_campaign_owner
    ON campaign(owner_id);

CREATE INDEX idx_campaign_name
    ON campaign(name);