-- Transcripts and report cards must not change when a subject is renamed or its
-- credits are edited, so each enrollment keeps its own copy.
ALTER TABLE enrollments
    ADD COLUMN subject_code VARCHAR(255),
    ADD COLUMN subject_name VARCHAR(255),
    ADD COLUMN credits INTEGER CHECK (credits >= 0),
    -- TRUE when the copy was taken by this migration, not when the student enrolled.
    ADD COLUMN snapshot_backfilled BOOLEAN NOT NULL DEFAULT FALSE;

-- Earlier values were never recorded. What is copied here is what the school's
-- documents show today; nothing older is reconstructed.
UPDATE enrollments e
SET subject_code = s.code,
    subject_name = s.name,
    credits = COALESCE(s.credits, 1),
    snapshot_backfilled = TRUE
FROM subjects s
WHERE s.id = e.subject_id;

INSERT INTO data_migration_notes (migration, table_name, note)
SELECT 'V60', 'enrollments', COUNT(*) || ' enrollment(s) took the subject code, name and credits as they were '
    || 'at migration time (snapshot_backfilled). Check them if a subject was changed earlier.'
FROM enrollments WHERE snapshot_backfilled
HAVING COUNT(*) > 0;
