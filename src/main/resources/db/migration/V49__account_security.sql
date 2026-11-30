-- Audit H5, H6. Raising token_version invalidates every token issued earlier.
ALTER TABLE users
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN password_changed_at TIMESTAMP;
