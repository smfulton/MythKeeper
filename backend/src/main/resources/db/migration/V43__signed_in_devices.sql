-- The list of signed-in devices: what each sign-in was made from ("Firefox on Windows", never the
-- browser's full description or an address) and when. Every token of a sign-in carries both.
ALTER TABLE refresh_token ADD COLUMN device VARCHAR(60);
ALTER TABLE refresh_token ADD COLUMN signed_in_at TIMESTAMP WITH TIME ZONE;

UPDATE refresh_token t
SET signed_in_at = f.started
FROM (SELECT family_id, MIN(created_at) AS started FROM refresh_token GROUP BY family_id) f
WHERE f.family_id = t.family_id;

ALTER TABLE refresh_token ALTER COLUMN signed_in_at SET NOT NULL;
ALTER TABLE refresh_token ALTER COLUMN signed_in_at SET DEFAULT NOW();

-- Asked on every request: is this sign-in still live? Rotated tokens stay in the table for weeks.
CREATE INDEX idx_refresh_token_live_family ON refresh_token (family_id) WHERE revoked_at IS NULL;
