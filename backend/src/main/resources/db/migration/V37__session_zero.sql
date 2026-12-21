-- Session zero: what the table agrees on before play. One per campaign, made when a GM first writes it.
CREATE TABLE session_zero (
    campaign_id BIGINT PRIMARY KEY REFERENCES campaign (id) ON DELETE CASCADE,
    tone TEXT,
    house_rules TEXT,
    expectations TEXT,
    -- Goes up when a GM changes it and asks the table to accept it again.
    version INT NOT NULL DEFAULT 1,
    updated_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(255)
);

-- Which version each member accepted, and when. Gone with the membership.
CREATE TABLE session_zero_acceptance (
    campaign_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    version INT NOT NULL,
    accepted_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (campaign_id, user_id),
    FOREIGN KEY (campaign_id, user_id) REFERENCES campaign_member (campaign_id, user_id) ON DELETE CASCADE
);
