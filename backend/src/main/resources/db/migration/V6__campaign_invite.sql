CREATE TABLE campaign_invite (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    invite_code VARCHAR(32) NOT NULL UNIQUE,

    role VARCHAR(20) NOT NULL DEFAULT 'PLAYER',

    expires_at TIMESTAMP,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_campaign_invite_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_campaign_invite_campaign
    ON campaign_invite(campaign_id);

CREATE INDEX idx_campaign_invite_code
    ON campaign_invite(invite_code);