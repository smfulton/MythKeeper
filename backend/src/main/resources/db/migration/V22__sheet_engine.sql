-- Character sheets: a template describes the fields, a character holds the values.
CREATE TABLE sheet_template (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL,
    -- What the backend calls a template MythKeeper comes with.
    template_key VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    -- Raise it with every change of the definition: the backend keeps the last one it read.
    version INTEGER NOT NULL DEFAULT 1,
    definition JSONB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_sheet_template_public_id UNIQUE (public_id),
    CONSTRAINT uq_sheet_template_key UNIQUE (template_key),
    CONSTRAINT ck_sheet_template_version CHECK (version >= 1)
);

-- What every character had until now. "profile" ties a field to the character's own column, so
-- nothing has to be copied and the quick edit form keeps working.
INSERT INTO sheet_template (public_id, template_key, name, definition) VALUES ('BasicSheet11', 'basic', 'Basic', '{
    "sections": [
        {
            "key": "profile",
            "label": "Profile",
            "fields": [
                {"key": "race", "type": "TEXT", "label": "Race / Ancestry", "profile": "RACE"},
                {"key": "class", "type": "TEXT", "label": "Class", "profile": "CLASS"},
                {"key": "level", "type": "NUMBER", "label": "Level", "profile": "LEVEL", "min": 1, "max": 30},
                {"key": "description", "type": "LONG_TEXT", "label": "Description", "profile": "DESCRIPTION"}
            ]
        }
    ],
    "roles": {"summary": "Level {level} · {race} {class}"}
}');

ALTER TABLE player_character
    ADD COLUMN sheet_template_id BIGINT,
    ADD COLUMN sheet_values JSONB NOT NULL DEFAULT '{}';

UPDATE player_character SET sheet_template_id = (SELECT id FROM sheet_template WHERE template_key = 'basic');

ALTER TABLE player_character
    ALTER COLUMN sheet_template_id SET NOT NULL,
    ADD CONSTRAINT fk_player_character_sheet_template
        FOREIGN KEY (sheet_template_id) REFERENCES sheet_template(id),
    ADD CONSTRAINT ck_player_character_sheet_values CHECK (jsonb_typeof(sheet_values) = 'object');

CREATE INDEX ix_player_character_sheet_template ON player_character(sheet_template_id);
