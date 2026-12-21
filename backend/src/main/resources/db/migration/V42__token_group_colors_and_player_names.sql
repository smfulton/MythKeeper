-- 4.20 round 2: a colour per enemy group, and the name players see on an enemy when it differs from the GM's.
ALTER TABLE map_token_group ADD COLUMN color VARCHAR(10);
ALTER TABLE map_token ADD COLUMN player_name VARCHAR(100);
