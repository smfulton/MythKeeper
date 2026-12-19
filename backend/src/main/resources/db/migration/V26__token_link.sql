-- Version 4 of the 5th Edition fantasy preset: the role "conditions" says where the sheet keeps them, so that the
-- character's tokens show those. No field changes.
UPDATE sheet_template
SET version = 4, updated_at = CURRENT_TIMESTAMP,
    definition = jsonb_set(definition, '{roles,conditions}', '{"list": "conditions", "name": "name", "rounds": "rounds"}')
WHERE template_key = 'fifth-edition';

-- From now on the sheet's hit points and conditions count for the tokens of these characters. What was only on a
-- token goes to the sheet; with tokens on several maps, the one changed last. The tokens' own columns stay as
-- they are, for when a character goes back to a template without these roles.
UPDATE player_character c
SET sheet_values = jsonb_set(c.sheet_values, '{hp}', jsonb_build_object('current', GREATEST(t.hp, 0), 'max', t.max_hp))
FROM (
    SELECT DISTINCT ON (player_character_id) player_character_id, hp, max_hp
    FROM map_token
    WHERE player_character_id IS NOT NULL AND hp IS NOT NULL AND max_hp IS NOT NULL
    ORDER BY player_character_id, updated_at DESC, id DESC
) t, sheet_template s
WHERE t.player_character_id = c.id AND s.id = c.sheet_template_id AND s.template_key = 'fifth-edition'
  AND c.sheet_values -> 'hp' IS NULL;

-- A token has one condition a line; one that lasts is written as "Poisoned (3)".
UPDATE player_character c
SET sheet_values = jsonb_set(c.sheet_values, '{conditions}', COALESCE(c.sheet_values -> 'conditions', '[]') || (
    SELECT jsonb_agg(
        CASE WHEN line ~ '\S\s*\(\d{1,3}\)$'
            THEN jsonb_build_object('name', regexp_replace(line, '\s*\(\d{1,3}\)$', ''),
                                    'rounds', substring(line FROM '\((\d{1,3})\)$')::INT)
            ELSE jsonb_build_object('name', line)
        END ORDER BY place)
    FROM unnest(t.missing) WITH ORDINALITY AS m (line, place)
))
FROM (
    SELECT latest.player_character_id, array_agg(line ORDER BY place) AS missing
    FROM (
        SELECT DISTINCT ON (player_character_id) player_character_id, conditions
        FROM map_token
        WHERE player_character_id IS NOT NULL AND conditions IS NOT NULL
        ORDER BY player_character_id, updated_at DESC, id DESC
    ) latest
    JOIN player_character p ON p.id = latest.player_character_id
    CROSS JOIN unnest(string_to_array(latest.conditions, chr(10))) WITH ORDINALITY AS l (line, place)
    WHERE line <> '' AND NOT EXISTS (
        SELECT 1 FROM jsonb_array_elements(COALESCE(p.sheet_values -> 'conditions', '[]')) AS known
        WHERE lower(known ->> 'name') = lower(regexp_replace(line, '\s*\(\d{1,3}\)$', '')))
    GROUP BY latest.player_character_id
) t, sheet_template s
WHERE t.player_character_id = c.id AND s.id = c.sheet_template_id AND s.template_key = 'fifth-edition';
