-- ACTIVE, or COMPLETED / ARCHIVED: then read-only until the owner opens it again.
ALTER TABLE campaign ADD COLUMN status VARCHAR(12) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE campaign ADD COLUMN status_changed_at TIMESTAMPTZ;
