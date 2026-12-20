-- Lines (never in this game) and veils (it happens, but off-screen). Any member may add one. Who did, and when,
-- is not stored on purpose: the table is told that nobody can find out.
CREATE TABLE safety_topic (
    id BIGSERIAL PRIMARY KEY,

    public_id CHAR(12) NOT NULL UNIQUE,

    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,

    kind VARCHAR(10) NOT NULL CHECK (kind IN ('LINE', 'VEIL')),

    text VARCHAR(200) NOT NULL
);

CREATE UNIQUE INDEX uq_safety_topic ON safety_topic (campaign_id, kind, lower(text));

-- The last tap of the X-card that no GM has closed yet, as a random id that is new with every tap. Never add who
-- tapped, when, or how often.
ALTER TABLE live_session ADD COLUMN x_card_tap CHAR(12);
