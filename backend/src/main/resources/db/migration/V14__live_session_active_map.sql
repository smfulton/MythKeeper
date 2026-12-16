-- The map the players see during a live session. Deleting the map clears it.
ALTER TABLE live_session
    ADD COLUMN active_map_id BIGINT;

ALTER TABLE live_session
    ADD CONSTRAINT fk_live_session_active_map
        FOREIGN KEY (active_map_id)
        REFERENCES campaign_map(id)
        ON DELETE SET NULL;

CREATE INDEX idx_live_session_active_map ON live_session (active_map_id);
