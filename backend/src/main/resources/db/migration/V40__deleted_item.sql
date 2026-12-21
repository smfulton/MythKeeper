-- Recently deleted: a copy of a deleted NPC, quest, location or session log entry, kept 30 days so a GM can
-- bring it back (with the same public id) or delete it for good. What pointed at it is listed in data, to relink.
CREATE TABLE deleted_item (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    kind VARCHAR(12) NOT NULL CHECK (kind IN ('NPC', 'QUEST', 'LOCATION', 'SESSION')),
    title VARCHAR(255) NOT NULL,
    data JSONB NOT NULL,
    deleted_by VARCHAR(255),
    deleted_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_deleted_item_campaign ON deleted_item (campaign_id, deleted_at DESC);
