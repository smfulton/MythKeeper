-- 5th Edition creature sizes. Characters and NPCs have one, and their tokens start with it.
ALTER TABLE player_character
    ADD COLUMN creature_size VARCHAR(12) NOT NULL DEFAULT 'MEDIUM',
    ADD CONSTRAINT ck_player_character_creature_size
        CHECK (creature_size IN ('TINY', 'SMALL', 'MEDIUM', 'LARGE', 'HUGE', 'GARGANTUAN'));

ALTER TABLE npc
    ADD COLUMN creature_size VARCHAR(12) NOT NULL DEFAULT 'MEDIUM',
    ADD CONSTRAINT ck_npc_creature_size
        CHECK (creature_size IN ('TINY', 'SMALL', 'MEDIUM', 'LARGE', 'HUGE', 'GARGANTUAN'));

-- A token's size stays the squares it takes up along each side, now with half a square for Tiny.
ALTER TABLE map_token
    DROP CONSTRAINT ck_map_token_size,
    ALTER COLUMN size TYPE DOUBLE PRECISION,
    ADD COLUMN creature_size VARCHAR(12) NOT NULL DEFAULT 'MEDIUM',
    -- Enemies only: the size they were added with. Others go back to their character's or NPC's.
    ADD COLUMN normal_size VARCHAR(12);

-- Old tokens keep their squares and get the matching name.
UPDATE map_token
SET creature_size = CASE size WHEN 1 THEN 'MEDIUM' WHEN 2 THEN 'LARGE' WHEN 3 THEN 'HUGE' ELSE 'GARGANTUAN' END;

UPDATE map_token SET normal_size = creature_size WHERE kind = 'ENEMY';

ALTER TABLE map_token
    ADD CONSTRAINT ck_map_token_size CHECK (
        (creature_size = 'TINY' AND size = 0.5)
        OR (creature_size IN ('SMALL', 'MEDIUM') AND size = 1)
        OR (creature_size = 'LARGE' AND size = 2)
        OR (creature_size = 'HUGE' AND size = 3)
        OR (creature_size = 'GARGANTUAN' AND size IN (4, 5, 6))
    ),
    ADD CONSTRAINT ck_map_token_normal_size
        CHECK (normal_size IN ('TINY', 'SMALL', 'MEDIUM', 'LARGE', 'HUGE', 'GARGANTUAN'));
