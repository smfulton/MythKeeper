-- Initiative: each token's score, and on the map whose turn it is. combat_round 0 = no combat.
ALTER TABLE map_token
    ADD COLUMN initiative INTEGER;

ALTER TABLE campaign_map
    ADD COLUMN combat_round INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN turn_token_id BIGINT REFERENCES map_token (id) ON DELETE SET NULL;

CREATE INDEX idx_campaign_map_turn_token ON campaign_map (turn_token_id);

-- Some systems have no initiative order.
ALTER TABLE campaign
    ADD COLUMN initiative_enabled BOOLEAN NOT NULL DEFAULT TRUE;
