-- What went wrong, for the status page: each kind of error once, and when it happened. Never who it happened to,
-- and never the text of an exception, which can quote what someone wrote. Kept for 30 days.
CREATE TABLE error_group (
    fingerprint VARCHAR(64) PRIMARY KEY,
    source VARCHAR(10) NOT NULL,
    place VARCHAR(200) NOT NULL,
    title VARCHAR(300) NOT NULL,
    detail TEXT NOT NULL,
    first_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE error_event (
    -- Shown to the person it happened to, who can pass it on
    code VARCHAR(8) PRIMARY KEY,
    fingerprint VARCHAR(64) NOT NULL REFERENCES error_group (fingerprint) ON DELETE CASCADE,
    happened_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_error_event_group ON error_event (fingerprint, happened_at);
CREATE INDEX idx_error_event_time ON error_event (happened_at);
