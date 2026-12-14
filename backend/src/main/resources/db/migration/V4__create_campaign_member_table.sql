CREATE TABLE campaign_member (
    campaign_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,

    role VARCHAR(20) NOT NULL DEFAULT 'PLAYER',

    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (campaign_id, user_id),

    CONSTRAINT fk_campaign_member_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_campaign_member_user
        FOREIGN KEY (user_id)
        REFERENCES app_user(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_campaign_member_user
    ON campaign_member(user_id);

CREATE INDEX idx_campaign_member_role
    ON campaign_member(role);