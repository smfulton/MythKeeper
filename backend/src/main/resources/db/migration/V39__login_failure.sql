-- Wrong passwords, to slow down guessing: by the username as typed (lower case, whether or not it exists) and by address.
-- Kept a day; a sign-in that works removes its username's.
CREATE TABLE login_failure (
    id BIGSERIAL PRIMARY KEY,
    username_key VARCHAR(255) NOT NULL,
    address VARCHAR(64) NOT NULL,
    failed_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_login_failure_username ON login_failure (username_key, failed_at);
CREATE INDEX idx_login_failure_address ON login_failure (address, failed_at);
