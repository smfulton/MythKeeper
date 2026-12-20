-- One row per campaign that has used its loot. Every change locks it first, so changes take turns.
CREATE TABLE party_loot (
    campaign_id BIGINT PRIMARY KEY REFERENCES campaign (id) ON DELETE CASCADE
);

-- The kinds of money this campaign counts, named by its GMs (gold, credits, ...).
CREATE TABLE loot_currency (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    name VARCHAR(30) NOT NULL
);

CREATE UNIQUE INDEX uq_loot_currency_name ON loot_currency (campaign_id, LOWER(name));

-- Loot a GM has prepared; only GMs know it exists. Giving it out moves what is in it to the party and deletes it.
CREATE TABLE loot_treasure (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL
);

CREATE INDEX idx_loot_treasure_campaign ON loot_treasure (campaign_id);

-- Held by a character, or prepared in a treasure, or (neither) in the party's stash.
CREATE TABLE loot_item (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    character_id BIGINT REFERENCES player_character (id) ON DELETE CASCADE,
    treasure_id BIGINT REFERENCES loot_treasure (id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    quantity BIGINT NOT NULL CHECK (quantity > 0),
    notes VARCHAR(1000),
    gm_notes VARCHAR(1000),
    CHECK (character_id IS NULL OR treasure_id IS NULL)
);

CREATE INDEX idx_loot_item_campaign ON loot_item (campaign_id);
CREATE INDEX idx_loot_item_character ON loot_item (character_id);
CREATE INDEX idx_loot_item_treasure ON loot_item (treasure_id);

CREATE TABLE loot_money (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    currency_id BIGINT NOT NULL REFERENCES loot_currency (id) ON DELETE CASCADE,
    character_id BIGINT REFERENCES player_character (id) ON DELETE CASCADE,
    treasure_id BIGINT REFERENCES loot_treasure (id) ON DELETE CASCADE,
    amount BIGINT NOT NULL CHECK (amount >= 0),
    CHECK (character_id IS NULL OR treasure_id IS NULL)
);

-- One purse of each kind per holder.
CREATE UNIQUE INDEX uq_loot_money_holder ON loot_money (currency_id, COALESCE(character_id, 0), COALESCE(treasure_id, 0));
CREATE INDEX idx_loot_money_campaign ON loot_money (campaign_id);
CREATE INDEX idx_loot_money_character ON loot_money (character_id);
CREATE INDEX idx_loot_money_treasure ON loot_money (treasure_id);

-- What happened to the loot that players can see, as finished text. Never holds anything about a treasure.
CREATE TABLE loot_log (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    text VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_loot_log_campaign ON loot_log (campaign_id, id DESC);
