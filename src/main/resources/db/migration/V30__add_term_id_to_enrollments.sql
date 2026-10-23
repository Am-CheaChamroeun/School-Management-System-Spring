ALTER TABLE enrollments ADD COLUMN term_id BIGINT REFERENCES terms(id);
