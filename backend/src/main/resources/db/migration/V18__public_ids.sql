-- Random public ids for everything users can see. The numeric ids stay as primary and foreign keys
-- but never leave the server. New rows get theirs from the backend (PublicIds), which uses the same
-- alphabet and length; this function only fills the existing rows.
CREATE FUNCTION new_public_id() RETURNS CHAR(12) LANGUAGE plpgsql VOLATILE AS $$
DECLARE
    alphabet CONSTANT TEXT := '123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz';
    result TEXT := '';
    bytes BYTEA;
    value INTEGER;
BEGIN
    LOOP
        bytes := uuid_send(gen_random_uuid());
        FOR i IN 0..15 LOOP
            -- Bytes 6 and 8 hold the UUID's version and variant, so they aren't fully random.
            CONTINUE WHEN i IN (6, 8);
            value := get_byte(bytes, i);
            -- 232 = 4 * 58: skipping the rest keeps every character equally likely.
            CONTINUE WHEN value >= 232;
            result := result || substr(alphabet, value % 58 + 1, 1);
            IF length(result) = 12 THEN
                RETURN result;
            END IF;
        END LOOP;
    END LOOP;
END;
$$;

-- The default runs once per existing row and is then dropped again.
DO $$
DECLARE
    name TEXT;
BEGIN
    FOREACH name IN ARRAY ARRAY[
        'campaign', 'campaign_invite', 'player_character', 'npc', 'location', 'quest', 'game_session',
        'campaign_map', 'map_token', 'live_session', 'live_message'
    ] LOOP
        EXECUTE format('ALTER TABLE %I ADD COLUMN public_id CHAR(12) NOT NULL DEFAULT new_public_id()', name);
        EXECUTE format('ALTER TABLE %I ALTER COLUMN public_id DROP DEFAULT', name);
        EXECUTE format('ALTER TABLE %I ADD CONSTRAINT %I UNIQUE (public_id)', name, 'uq_' || name || '_public_id');
    END LOOP;
END;
$$;

DROP FUNCTION new_public_id();
