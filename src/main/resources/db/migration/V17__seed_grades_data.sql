-- Derives enrollment_id from existing rows (via row number) instead of hardcoding
-- ids 1-45, so this seed works regardless of what the enrollment ids actually are.
INSERT INTO grades (enrollment_id, exam_type, score, exam_date)
SELECT e.id, 'QUIZ', 50 + ((e.rn * 7) % 51), DATE '2026-09-15'
FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn FROM enrollments) e;

INSERT INTO grades (enrollment_id, exam_type, score, exam_date)
SELECT e.id, 'MIDTERM', 55 + ((e.rn * 11) % 46), DATE '2026-10-01'
FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn FROM enrollments) e;
