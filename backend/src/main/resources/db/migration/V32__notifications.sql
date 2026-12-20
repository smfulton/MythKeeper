-- For texts that leave the app: an email can't ask the browser for its reader's time zone.
-- Null: not known, emails then say UTC.
ALTER TABLE app_user ADD COLUMN time_zone VARCHAR(50);

-- Set once the user has typed in a code that was sent to their address. Nothing else is sent there before.
-- Whatever changes the address has to clear it.
ALTER TABLE app_user ADD COLUMN email_confirmed_at TIMESTAMPTZ;

CREATE TABLE email_code (
    user_id BIGINT PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    code_hash VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    sent_at TIMESTAMPTZ NOT NULL,
    -- How many codes were sent since then: a few a day, so that nobody's inbox can be filled from here.
    sent_count INTEGER NOT NULL,
    counted_since TIMESTAMPTZ NOT NULL
);

-- What each person wants to hear about, where it differs from the default (in the app, not by email).
CREATE TABLE notification_preference (
    user_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    category VARCHAR(20) NOT NULL,
    level VARCHAR(10) NOT NULL CHECK (level IN ('OFF', 'APP', 'EMAIL')),
    PRIMARY KEY (user_id, category)
);

-- A notification points at what it is about and holds no text: what it says is read from there each time,
-- and only if its reader may still see it. It goes with the thing, with the membership and with the campaign.
CREATE TABLE notification (
    id BIGSERIAL PRIMARY KEY,
    public_id CHAR(12) NOT NULL UNIQUE,
    campaign_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    kind VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    read_at TIMESTAMPTZ,

    scheduled_session_id BIGINT REFERENCES scheduled_session (id) ON DELETE CASCADE,
    -- A cancelled session is gone, so these two are kept (every member could see them).
    cancelled_title VARCHAR(150),
    cancelled_starts_at TIMESTAMPTZ,
    schedule_poll_id BIGINT REFERENCES schedule_poll (id) ON DELETE CASCADE,
    handout_id BIGINT REFERENCES handout (id) ON DELETE CASCADE,
    live_message_id BIGINT REFERENCES live_message (id) ON DELETE CASCADE,
    map_id BIGINT REFERENCES campaign_map (id) ON DELETE CASCADE,
    token_id BIGINT REFERENCES map_token (id) ON DELETE CASCADE,
    -- Who joined.
    member_id BIGINT,

    -- Set while an email about it is still to be sent.
    email_due_at TIMESTAMPTZ,
    emailed_at TIMESTAMPTZ,
    email_attempts INTEGER NOT NULL DEFAULT 0,

    FOREIGN KEY (campaign_id, user_id) REFERENCES campaign_member (campaign_id, user_id) ON DELETE CASCADE,
    FOREIGN KEY (campaign_id, member_id) REFERENCES campaign_member (campaign_id, user_id) ON DELETE CASCADE
);

CREATE INDEX idx_notification_user ON notification (user_id, id DESC);
CREATE INDEX idx_notification_member ON notification (campaign_id, user_id);
CREATE INDEX idx_notification_joined ON notification (campaign_id, member_id) WHERE member_id IS NOT NULL;
CREATE INDEX idx_notification_email ON notification (email_due_at) WHERE email_due_at IS NOT NULL;
CREATE INDEX idx_notification_session ON notification (scheduled_session_id) WHERE scheduled_session_id IS NOT NULL;
CREATE INDEX idx_notification_poll ON notification (schedule_poll_id) WHERE schedule_poll_id IS NOT NULL;
CREATE INDEX idx_notification_handout ON notification (handout_id) WHERE handout_id IS NOT NULL;
CREATE INDEX idx_notification_message ON notification (live_message_id) WHERE live_message_id IS NOT NULL;
CREATE INDEX idx_notification_map ON notification (map_id) WHERE map_id IS NOT NULL;
CREATE INDEX idx_notification_token ON notification (token_id) WHERE token_id IS NOT NULL;

-- When to remind the members of it; null once that is done. Set again when the session is moved.
ALTER TABLE scheduled_session ADD COLUMN remind_at TIMESTAMPTZ;
UPDATE scheduled_session SET remind_at = starts_at - INTERVAL '1 day' WHERE starts_at > now();
CREATE INDEX idx_scheduled_session_remind ON scheduled_session (remind_at) WHERE remind_at IS NOT NULL;
