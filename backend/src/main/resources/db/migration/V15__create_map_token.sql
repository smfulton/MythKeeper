-- Tokens on a map. x and y are fractions of the image's width and height (0..1), so adding a grid
-- or rescaling later never moves anything.
CREATE TABLE map_token (
    id BIGSERIAL PRIMARY KEY,

    map_id BIGINT NOT NULL,

    kind VARCHAR(10) NOT NULL,

    -- Per map and kind: P1, N1, E1. Never reused until the map is cleared.
    number INTEGER NOT NULL,

    -- A PC token points at its character, an NPC token at its NPC; an enemy has only a name.
    player_character_id BIGINT,
    npc_id BIGINT,
    name VARCHAR(100),

    x DOUBLE PRECISION NOT NULL,
    y DOUBLE PRECISION NOT NULL,

    size INTEGER NOT NULL DEFAULT 1,
    rotation INTEGER NOT NULL DEFAULT 0,

    hidden BOOLEAN NOT NULL DEFAULT FALSE,
    locked BOOLEAN NOT NULL DEFAULT FALSE,

    hp INTEGER,
    max_hp INTEGER,

    -- Condition names, one per line.
    conditions TEXT,

    -- Bumped on every change; moves carry it so a stale move shows in the logs.
    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_map_token_map FOREIGN KEY (map_id) REFERENCES campaign_map(id) ON DELETE CASCADE,
    CONSTRAINT fk_map_token_character FOREIGN KEY (player_character_id) REFERENCES player_character(id) ON DELETE CASCADE,
    CONSTRAINT fk_map_token_npc FOREIGN KEY (npc_id) REFERENCES npc(id) ON DELETE CASCADE,

    CONSTRAINT ck_map_token_kind CHECK (kind IN ('PC', 'NPC', 'ENEMY')),
    CONSTRAINT ck_map_token_ref CHECK (
        (kind = 'PC' AND player_character_id IS NOT NULL AND npc_id IS NULL)
        OR (kind = 'NPC' AND npc_id IS NOT NULL AND player_character_id IS NULL)
        OR (kind = 'ENEMY' AND name IS NOT NULL AND player_character_id IS NULL AND npc_id IS NULL)
    ),
    CONSTRAINT ck_map_token_position CHECK (x >= 0 AND x <= 1 AND y >= 0 AND y <= 1),
    CONSTRAINT ck_map_token_size CHECK (size BETWEEN 1 AND 6),
    CONSTRAINT uq_map_token_number UNIQUE (map_id, kind, number)
);

CREATE INDEX idx_map_token_map ON map_token (map_id);

-- One token per character and per NPC on a map.
CREATE UNIQUE INDEX uq_map_token_character ON map_token (map_id, player_character_id) WHERE player_character_id IS NOT NULL;
CREATE UNIQUE INDEX uq_map_token_npc ON map_token (map_id, npc_id) WHERE npc_id IS NOT NULL;

-- The next number to hand out per kind, so removed numbers aren't reused until the map is cleared.
ALTER TABLE campaign_map
    ADD COLUMN next_pc_number INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN next_npc_number INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN next_enemy_number INTEGER NOT NULL DEFAULT 1;
