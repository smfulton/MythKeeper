-- The next game sessions. Times are instants (TIMESTAMPTZ); every reader sees them in their own time zone.
CREATE TABLE scheduled_session (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL CHECK (ends_at > starts_at),
    place VARCHAR(300),
    notes VARCHAR(2000),
    -- Goes up with every change, so that a calendar replaces the event it already has.
    revision INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX idx_scheduled_session_campaign ON scheduled_session (campaign_id, ends_at);

-- Who is coming. A member who leaves the campaign takes their answers with them, here and in the polls.
CREATE TABLE scheduled_session_answer (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES scheduled_session (id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    answer VARCHAR(10) NOT NULL CHECK (answer IN ('YES', 'MAYBE', 'NO')),
    UNIQUE (session_id, user_id),
    FOREIGN KEY (campaign_id, user_id) REFERENCES campaign_member (campaign_id, user_id) ON DELETE CASCADE
);

CREATE INDEX idx_scheduled_session_answer_member ON scheduled_session_answer (campaign_id, user_id);

-- Which of these dates suits you? Picking one makes it a scheduled session and deletes the poll.
CREATE TABLE schedule_poll (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL REFERENCES campaign (id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0),
    place VARCHAR(300),
    notes VARCHAR(2000)
);

CREATE INDEX idx_schedule_poll_campaign ON schedule_poll (campaign_id);

CREATE TABLE schedule_poll_option (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    poll_id BIGINT NOT NULL REFERENCES schedule_poll (id) ON DELETE CASCADE,
    starts_at TIMESTAMPTZ NOT NULL,
    UNIQUE (poll_id, starts_at)
);

CREATE TABLE schedule_poll_vote (
    id BIGSERIAL PRIMARY KEY,
    option_id BIGINT NOT NULL REFERENCES schedule_poll_option (id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    answer VARCHAR(10) NOT NULL CHECK (answer IN ('YES', 'MAYBE', 'NO')),
    UNIQUE (option_id, user_id),
    FOREIGN KEY (campaign_id, user_id) REFERENCES campaign_member (campaign_id, user_id) ON DELETE CASCADE
);

CREATE INDEX idx_schedule_poll_vote_member ON schedule_poll_vote (campaign_id, user_id);
