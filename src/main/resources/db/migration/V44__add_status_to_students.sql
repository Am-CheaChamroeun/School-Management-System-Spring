-- DEFAULT 'ACTIVE' backfills every existing student in the same statement.
ALTER TABLE students ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
