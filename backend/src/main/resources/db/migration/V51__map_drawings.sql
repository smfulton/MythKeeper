-- Drawings on a map. state is what is there now (lines, fills or a text, see DrawingState), as JSON kept as text so
-- that two states can be compared; NULL once erased, while an undo may still bring it back.
CREATE TABLE map_drawing (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    map_id BIGINT NOT NULL REFERENCES campaign_map (id) ON DELETE CASCADE,
    author_id BIGINT REFERENCES app_user (id) ON DELETE SET NULL,
    by_gm BOOLEAN NOT NULL,
    gm_only BOOLEAN NOT NULL DEFAULT FALSE,
    color CHAR(7) NOT NULL,
    size DOUBLE PRECISION NOT NULL,
    marker BOOLEAN NOT NULL DEFAULT FALSE,
    state TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_map_drawing_map ON map_drawing (map_id, id);
CREATE INDEX idx_map_drawing_author ON map_drawing (author_id);

-- What someone did on a map (drew, erased, cleared), to undo and redo it.
CREATE TABLE map_drawing_action (
    id BIGSERIAL PRIMARY KEY,
    map_id BIGINT NOT NULL REFERENCES campaign_map (id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    undone BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_map_drawing_action_map ON map_drawing_action (map_id, user_id, id);
CREATE INDEX idx_map_drawing_action_user ON map_drawing_action (user_id);

CREATE TABLE map_drawing_step (
    id BIGSERIAL PRIMARY KEY,
    action_id BIGINT NOT NULL REFERENCES map_drawing_action (id) ON DELETE CASCADE,
    drawing_id BIGINT NOT NULL REFERENCES map_drawing (id) ON DELETE CASCADE,
    state_before TEXT,
    state_after TEXT
);

CREATE INDEX idx_map_drawing_step_action ON map_drawing_step (action_id);
CREATE INDEX idx_map_drawing_step_drawing ON map_drawing_step (drawing_id);

ALTER TABLE campaign ADD COLUMN players_draw BOOLEAN NOT NULL DEFAULT TRUE;
