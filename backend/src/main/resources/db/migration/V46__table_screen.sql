-- The table screen: a private link that shows the live table on a TV or projector, without signing in. Watch only.
-- No row: switched off. The code is all that someone needs to watch, so a new link replaces it.
CREATE TABLE table_screen (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL UNIQUE REFERENCES campaign (id) ON DELETE CASCADE,
    code VARCHAR(32) NOT NULL UNIQUE,
    show_initiative BOOLEAN NOT NULL DEFAULT TRUE,
    show_dice BOOLEAN NOT NULL DEFAULT TRUE,
    follow_turn BOOLEAN NOT NULL DEFAULT TRUE,
    curtain BOOLEAN NOT NULL DEFAULT FALSE,
    handout_id BIGINT REFERENCES handout (id) ON DELETE SET NULL
);

CREATE INDEX idx_table_screen_handout ON table_screen (handout_id);
