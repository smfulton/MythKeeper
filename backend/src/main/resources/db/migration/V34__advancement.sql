-- How characters advance here: XP shows and awards experience points; MILESTONES awards levels only.
ALTER TABLE campaign ADD COLUMN advancement VARCHAR(12) NOT NULL DEFAULT 'MILESTONES';

-- Experience points, changed only by awards (and taking one back).
ALTER TABLE player_character ADD COLUMN xp BIGINT NOT NULL DEFAULT 0 CHECK (xp >= 0);

-- An award a GM gave: XP or levels, with why.
CREATE TABLE advancement_award (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    kind VARCHAR(8) NOT NULL,
    reason VARCHAR(500),
    awarded_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_advancement_award_campaign ON advancement_award (campaign_id, id);

-- Who got how much of an award. The name stays when the character is deleted.
CREATE TABLE advancement_share (
    id BIGSERIAL PRIMARY KEY,
    award_id BIGINT NOT NULL REFERENCES advancement_award (id) ON DELETE CASCADE,
    character_id BIGINT REFERENCES player_character (id) ON DELETE SET NULL,
    character_name VARCHAR(100) NOT NULL,
    amount BIGINT NOT NULL CHECK (amount > 0)
);

CREATE INDEX idx_advancement_share_award ON advancement_share (award_id);
CREATE INDEX idx_advancement_share_character ON advancement_share (character_id);
