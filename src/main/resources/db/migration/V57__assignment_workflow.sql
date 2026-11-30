-- Assignment drafts, feedback, resubmission and private attachments.

-- Existing assignments were visible to students, so they stay published.
ALTER TABLE assignments
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED'
        CONSTRAINT assignments_status_check CHECK (status IN ('DRAFT', 'PUBLISHED')),
    ADD COLUMN published_at TIMESTAMP,
    ADD COLUMN max_score NUMERIC(6, 2) CONSTRAINT assignments_max_score_check CHECK (max_score > 0);

ALTER TABLE submissions
    ADD COLUMN review_state VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED'
        CONSTRAINT submissions_review_state_check CHECK (review_state IN ('SUBMITTED', 'RETURNED', 'GRADED')),
    ADD COLUMN attempt INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN score NUMERIC(6, 2) CONSTRAINT submissions_score_check CHECK (score >= 0),
    ADD COLUMN feedback VARCHAR(2000),
    ADD COLUMN reviewed_by BIGINT REFERENCES users(id),
    ADD COLUMN reviewed_at TIMESTAMP,
    ADD COLUMN resubmit_by DATE;

-- What a student had handed in before each resubmission.
CREATE TABLE submission_attempts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    submission_id BIGINT NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
    attempt INTEGER NOT NULL,
    content VARCHAR(4000) NOT NULL,
    submitted_at TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL,
    score NUMERIC(6, 2),
    feedback VARCHAR(2000),
    reviewed_by BIGINT REFERENCES users(id),
    reviewed_at TIMESTAMP,
    CONSTRAINT submission_attempts_uq UNIQUE (submission_id, attempt)
);

-- File contents live on disk under storage_key; only the description is here.
CREATE TABLE attachments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    assignment_id BIGINT REFERENCES assignments(id),
    submission_id BIGINT REFERENCES submissions(id),
    attempt INTEGER,
    original_name VARCHAR(200) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    storage_key VARCHAR(40) NOT NULL,
    uploaded_by BIGINT NOT NULL,
    uploaded_at TIMESTAMP NOT NULL,
    CONSTRAINT attachments_storage_key_uq UNIQUE (storage_key),
    CONSTRAINT attachments_owner_check CHECK ((assignment_id IS NULL) <> (submission_id IS NULL))
);
CREATE INDEX idx_attachments_assignment ON attachments (assignment_id);
CREATE INDEX idx_attachments_submission ON attachments (submission_id);
