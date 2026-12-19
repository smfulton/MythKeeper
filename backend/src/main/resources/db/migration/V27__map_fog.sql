-- Fog of war, per map; off for every map that exists. fog_revealed is the revealed part of the picture as a
-- bitmap (see FogMask), NULL while nothing is. fog_version grows with every change, so pages can tell which
-- of two copies is newer.
ALTER TABLE campaign_map
    ADD COLUMN fog_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN fog_revealed BYTEA,
    ADD COLUMN fog_version BIGINT NOT NULL DEFAULT 0;
