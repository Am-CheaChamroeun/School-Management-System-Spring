-- Audit C4, C5, M8, M9, M10. Existing rows are never deleted; anything that
-- breaks a new rule is flagged and listed in data_migration_notes.

CREATE TABLE data_migration_notes (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    migration VARCHAR(20) NOT NULL,
    table_name VARCHAR(63) NOT NULL,
    row_id BIGINT,
    note VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE invoices
    ADD COLUMN paid_amount NUMERIC(10, 2) NOT NULL DEFAULT 0,
    ADD COLUMN adjustment_amount NUMERIC(10, 2) NOT NULL DEFAULT 0,
    ADD COLUMN legacy_overpaid BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN legacy_duplicate BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN cancelled_at TIMESTAMP,
    ADD COLUMN cancelled_by BIGINT REFERENCES users(id),
    ADD COLUMN cancellation_reason VARCHAR(500),
    ADD COLUMN overdue_notified_at TIMESTAMP,
    ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE payments
    ADD COLUMN kind VARCHAR(20) NOT NULL DEFAULT 'PAYMENT',
    ADD COLUMN reversed_payment_id BIGINT REFERENCES payments(id),
    ADD COLUMN reason VARCHAR(500),
    ADD COLUMN reference VARCHAR(100),
    ADD COLUMN idempotency_key VARCHAR(100),
    ADD COLUMN recorded_by BIGINT REFERENCES users(id),
    ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

CREATE UNIQUE INDEX payments_idempotency_key_uq ON payments (idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE TABLE invoice_adjustments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES invoices(id),
    type VARCHAR(20) NOT NULL,
    amount NUMERIC(10, 2) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    idempotency_key VARCHAR(100),
    created_by BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT invoice_adjustments_sign_check CHECK (
        (type = 'CHARGE' AND amount > 0) OR (type IN ('DISCOUNT', 'SCHOLARSHIP', 'CREDIT') AND amount < 0))
);
CREATE INDEX idx_invoice_adjustments_invoice ON invoice_adjustments (invoice_id);
CREATE UNIQUE INDEX invoice_adjustments_idempotency_key_uq ON invoice_adjustments (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

-- The old overdue job already notified these, so they must not be notified again.
UPDATE invoices SET overdue_notified_at = CURRENT_TIMESTAMP WHERE status = 'OVERDUE';

UPDATE invoices i SET paid_amount = p.total
FROM (SELECT invoice_id, SUM(amount) AS total FROM payments GROUP BY invoice_id) p
WHERE p.invoice_id = i.id;

UPDATE invoices SET legacy_overpaid = TRUE WHERE paid_amount > amount;
INSERT INTO data_migration_notes (migration, table_name, row_id, note)
SELECT 'V47', 'invoices', id, 'Recorded payments ' || paid_amount || ' exceed invoice amount ' || amount
    || '. Review and record a reversal.' FROM invoices WHERE legacy_overpaid;

-- Keep the earliest invoice per (student, fee structure) as the canonical one.
UPDATE invoices i SET legacy_duplicate = TRUE
WHERE i.fee_structure_id IS NOT NULL AND i.status <> 'CANCELLED' AND EXISTS (
    SELECT 1 FROM invoices o WHERE o.student_id = i.student_id AND o.fee_structure_id = i.fee_structure_id
        AND o.status <> 'CANCELLED' AND o.id < i.id);
INSERT INTO data_migration_notes (migration, table_name, row_id, note)
SELECT 'V47', 'invoices', id, 'Duplicate generated invoice for the same student and fee structure.'
FROM invoices WHERE legacy_duplicate;

CREATE UNIQUE INDEX invoices_student_fee_structure_uq ON invoices (student_id, fee_structure_id)
    WHERE fee_structure_id IS NOT NULL AND status <> 'CANCELLED' AND NOT legacy_duplicate;

ALTER TABLE invoices ADD CONSTRAINT invoices_paid_within_net_check
    CHECK (paid_amount >= 0 AND (legacy_overpaid OR paid_amount <= amount + adjustment_amount));
