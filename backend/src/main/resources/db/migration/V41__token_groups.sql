-- Enemies the GM handles as one: collapsed in the panel, hidden and locked together.
CREATE TABLE map_token_group (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    map_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_map_token_group_map FOREIGN KEY (map_id) REFERENCES campaign_map(id) ON DELETE CASCADE
);

CREATE INDEX idx_map_token_group_map ON map_token_group (map_id);

-- Null: in no group. A group outlives its last token, so undoing a removal can put it back.
ALTER TABLE map_token
    ADD COLUMN group_id BIGINT,
    ADD CONSTRAINT fk_map_token_group FOREIGN KEY (group_id) REFERENCES map_token_group(id) ON DELETE SET NULL;

CREATE INDEX idx_map_token_group ON map_token (group_id);
