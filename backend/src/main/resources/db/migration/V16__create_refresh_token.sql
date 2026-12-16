-- Refresh tokens for staying signed in. Only a SHA-256 hash of each token is stored. Every use
-- rotates the token: the old row is revoked and points at its replacement, and all tokens from one
-- sign-in share a family_id, so reusing an old token (a sign it was stolen) revokes the family.
CREATE TABLE refresh_token (
    id BIGSERIAL PRIMARY KEY,

    user_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,

    token_hash CHAR(64) NOT NULL UNIQUE,

    family_id UUID NOT NULL,

    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,

    revoked_at TIMESTAMP WITH TIME ZONE,

    replaced_by_id BIGINT REFERENCES refresh_token (id) ON DELETE SET NULL
);

CREATE INDEX idx_refresh_token_user ON refresh_token (user_id);
CREATE INDEX idx_refresh_token_family ON refresh_token (family_id);
CREATE INDEX idx_refresh_token_expires ON refresh_token (expires_at);
