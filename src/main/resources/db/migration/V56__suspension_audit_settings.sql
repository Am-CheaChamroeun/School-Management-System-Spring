-- Account suspension, an audit log and school settings.

-- Separate from "enabled": a withdrawn person who is later readmitted is re-enabled
-- automatically, a suspended one only by an administrator.
ALTER TABLE users
    ADD COLUMN suspended_at TIMESTAMP,
    ADD COLUMN suspended_by BIGINT REFERENCES users(id),
    ADD COLUMN suspension_reason VARCHAR(500);

-- No foreign keys: entries stay when the things they mention are deleted.
CREATE TABLE audit_log (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at TIMESTAMP NOT NULL,
    actor_user_id BIGINT,
    actor_role VARCHAR(20),
    method VARCHAR(10) NOT NULL,
    route VARCHAR(200) NOT NULL,
    path_parameters VARCHAR(500),
    status INTEGER NOT NULL,
    client_address VARCHAR(64),
    request_id VARCHAR(64)
);
CREATE INDEX idx_audit_log_occurred ON audit_log (occurred_at);
CREATE INDEX idx_audit_log_actor ON audit_log (actor_user_id, occurred_at);

-- One row.
CREATE TABLE school_settings (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    school_name VARCHAR(150) NOT NULL,
    address VARCHAR(300),
    phone_number VARCHAR(30),
    email VARCHAR(150),
    currency VARCHAR(3) NOT NULL,
    document_footer VARCHAR(300)
);
INSERT INTO school_settings (id, school_name, currency) VALUES (1, 'School', 'USD');
