-- Claimable characters: a character without an owner is waiting to be claimed by a player.
ALTER TABLE player_character
    ALTER COLUMN owner_id DROP NOT NULL,
    ADD COLUMN created_by_id BIGINT,
    ADD COLUMN claimed_at TIMESTAMP,
    -- Only this member can claim it (while unclaimed).
    ADD COLUMN reserved_for_id BIGINT,
    -- A player's claim waiting for the GM, in campaigns where the GM approves claims.
    ADD COLUMN claim_requested_by_id BIGINT;

-- Until now every character was made by the person who owns it.
UPDATE player_character SET created_by_id = owner_id, claimed_at = created_at;

-- A deleted account gives its characters back instead of deleting them.
ALTER TABLE player_character
    DROP CONSTRAINT fk_character_owner,
    ADD CONSTRAINT fk_character_owner
        FOREIGN KEY (owner_id) REFERENCES app_user(id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_character_created_by
        FOREIGN KEY (created_by_id) REFERENCES app_user(id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_character_reserved_for
        FOREIGN KEY (reserved_for_id) REFERENCES app_user(id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_character_claim_requested_by
        FOREIGN KEY (claim_requested_by_id) REFERENCES app_user(id) ON DELETE SET NULL,
    ADD CONSTRAINT ck_character_claimed_is_settled CHECK (
        owner_id IS NULL OR (reserved_for_id IS NULL AND claim_requested_by_id IS NULL)
    );

CREATE INDEX idx_player_character_campaign ON player_character (campaign_id);
CREATE INDEX idx_player_character_owner ON player_character (owner_id);

ALTER TABLE campaign
    ADD COLUMN max_characters_per_player INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN claims_locked BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN claims_need_approval BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN players_create_characters BOOLEAN NOT NULL DEFAULT TRUE,
    ADD CONSTRAINT ck_campaign_max_characters CHECK (max_characters_per_player BETWEEN 1 AND 20);

-- Campaigns where a player already has several characters keep room for them.
UPDATE campaign c
SET max_characters_per_player = LEAST(20, busiest.characters)
FROM (
    SELECT campaign_id, MAX(characters) AS characters
    FROM (
        SELECT pc.campaign_id, pc.owner_id, COUNT(*) AS characters
        FROM player_character pc
        JOIN campaign_member cm ON cm.campaign_id = pc.campaign_id AND cm.user_id = pc.owner_id
        WHERE cm.role = 'PLAYER'
        GROUP BY pc.campaign_id, pc.owner_id
    ) per_player
    GROUP BY campaign_id
) busiest
WHERE busiest.campaign_id = c.id AND busiest.characters > 1;
