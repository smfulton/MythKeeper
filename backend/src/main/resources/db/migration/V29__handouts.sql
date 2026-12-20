-- Handouts: a text, a picture or both that the GMs show to everyone or to chosen players. One that was not
-- shown yet is for GMs only. The picture belongs to this one handout; image_id is its public id, new with
-- every picture, so pages may keep one for as long as they like.
CREATE TABLE handout (
    id BIGSERIAL PRIMARY KEY,

    public_id CHAR(12) NOT NULL UNIQUE,

    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,

    title VARCHAR(100) NOT NULL,

    body TEXT,

    image_id CHAR(12) UNIQUE,

    image_key VARCHAR(200) UNIQUE,

    image_type VARCHAR(50),

    image_bytes BIGINT,

    -- Set while every member has it, also those who join later.
    shown_to_all_at TIMESTAMP WITH TIME ZONE,

    created_at TIMESTAMP WITH TIME ZONE NOT NULL,

    CHECK ((image_id IS NULL) = (image_key IS NULL)),
    CHECK (body IS NOT NULL OR image_id IS NOT NULL)
);

CREATE INDEX idx_handout_campaign ON handout (campaign_id);

-- The chosen players who have a handout. Someone who leaves the campaign loses it, and does not get it back
-- by joining again.
CREATE TABLE handout_reader (
    id BIGSERIAL PRIMARY KEY,

    handout_id BIGINT NOT NULL REFERENCES handout (id) ON DELETE CASCADE,

    campaign_id BIGINT NOT NULL,

    user_id BIGINT NOT NULL,

    shown_at TIMESTAMP WITH TIME ZONE NOT NULL,

    UNIQUE (handout_id, user_id),

    FOREIGN KEY (campaign_id, user_id) REFERENCES campaign_member (campaign_id, user_id) ON DELETE CASCADE
);

CREATE INDEX idx_handout_reader_member ON handout_reader (campaign_id, user_id);
