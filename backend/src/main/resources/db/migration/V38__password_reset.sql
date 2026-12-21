-- A link to set a new password, sent to the account's address. Only a hash of its token is kept; it works once.
CREATE TABLE password_reset (
    user_id BIGINT PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    sent_at TIMESTAMPTZ NOT NULL,
    -- How many links were sent since then: a few a day, so that nobody's inbox can be filled from here.
    sent_count INTEGER NOT NULL,
    counted_since TIMESTAMPTZ NOT NULL
);
