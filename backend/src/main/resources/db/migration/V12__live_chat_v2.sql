-- Live chat 2.0: drawn dice, whispers, emotes and "speak as".

-- Every die of every roll in the message, as JSON (see DiceRoll); null for older messages.
ALTER TABLE live_message ADD COLUMN roll_detail TEXT;

-- Several rolls per command make longer expression lists.
ALTER TABLE live_message ALTER COLUMN roll_expression TYPE VARCHAR(500);

-- A whisper's recipient (audience WHISPER).
ALTER TABLE live_message ADD COLUMN recipient_id BIGINT;
ALTER TABLE live_message
    ADD CONSTRAINT fk_live_message_recipient
        FOREIGN KEY (recipient_id)
        REFERENCES app_user(id)
        ON DELETE SET NULL;
CREATE INDEX idx_live_message_recipient ON live_message (recipient_id);

-- Who the message is shown as: a character or NPC name; null means the author themself.
ALTER TABLE live_message ADD COLUMN speaker_name VARCHAR(150);
ALTER TABLE live_message ADD COLUMN speaker_kind VARCHAR(20);
ALTER TABLE live_message
    ADD CONSTRAINT ck_live_message_speaker_kind
        CHECK (speaker_kind IS NULL OR speaker_kind IN ('CHARACTER', 'NPC'));

ALTER TABLE live_message DROP CONSTRAINT ck_live_message_kind;
ALTER TABLE live_message
    ADD CONSTRAINT ck_live_message_kind
        CHECK (kind IN ('CHAT', 'EMOTE', 'ROLL', 'PRIVATE_NOTE', 'PUBLIC_NOTE', 'DM_NOTE', 'SYSTEM'));

ALTER TABLE live_message DROP CONSTRAINT ck_live_message_audience;
ALTER TABLE live_message
    ADD CONSTRAINT ck_live_message_audience
        CHECK (audience IN ('TABLE', 'GM', 'AUTHOR', 'WHISPER'));
