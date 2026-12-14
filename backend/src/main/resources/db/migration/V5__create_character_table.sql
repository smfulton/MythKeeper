CREATE TABLE player_character (
    id BIGSERIAL PRIMARY KEY,

    campaign_id BIGINT NOT NULL,

    owner_id BIGINT NOT NULL,

    name VARCHAR(100) NOT NULL,

    race VARCHAR(100),

    class_name VARCHAR(100),

    level INTEGER NOT NULL DEFAULT 1,

    description TEXT,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,


    CONSTRAINT fk_character_campaign
        FOREIGN KEY (campaign_id)
        REFERENCES campaign(id)
        ON DELETE CASCADE,


    CONSTRAINT fk_character_owner
        FOREIGN KEY (owner_id)
        REFERENCES app_user(id)
        ON DELETE CASCADE
);