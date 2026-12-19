-- Pictures for tokens. A character or NPC has its own, which every token of it shows; an enemy token has one
-- itself, and several enemies may share it. A picture never changes: a new one is a new row, with a new
-- public id. released_at is set when the last enemy using it is gone; the file is kept for a day after that,
-- so the GM's undo can still bring the token back with its picture.
CREATE TABLE token_image (
    id BIGSERIAL PRIMARY KEY,

    public_id CHAR(12) NOT NULL UNIQUE,

    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,

    storage_key VARCHAR(200) NOT NULL UNIQUE,

    content_type VARCHAR(50) NOT NULL,

    size_bytes BIGINT NOT NULL,

    created_at TIMESTAMP NOT NULL,

    released_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_token_image_campaign ON token_image (campaign_id);
CREATE INDEX idx_token_image_released ON token_image (released_at) WHERE released_at IS NOT NULL;

ALTER TABLE player_character ADD COLUMN image_id BIGINT REFERENCES token_image (id) ON DELETE SET NULL;
ALTER TABLE npc ADD COLUMN image_id BIGINT REFERENCES token_image (id) ON DELETE SET NULL;
ALTER TABLE map_token ADD COLUMN image_id BIGINT REFERENCES token_image (id) ON DELETE SET NULL;

CREATE INDEX idx_player_character_image ON player_character (image_id);
CREATE INDEX idx_npc_image ON npc (image_id);
CREATE INDEX idx_map_token_image ON map_token (image_id);
