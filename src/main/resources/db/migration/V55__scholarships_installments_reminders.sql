-- Scholarships and discounts, installment plans, payment reminders. Existing money rows are not changed.

CREATE TABLE scholarships (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    mode VARCHAR(10) NOT NULL,
    value NUMERIC(10, 2) NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT scholarships_name_uq UNIQUE (name),
    CONSTRAINT scholarships_type_check CHECK (type IN ('SCHOLARSHIP', 'DISCOUNT')),
    CONSTRAINT scholarships_value_check CHECK (value > 0
        AND (mode = 'FIXED' OR (mode = 'PERCENT' AND value <= 100)))
);

CREATE TABLE student_scholarships (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id BIGINT NOT NULL REFERENCES students(id),
    scholarship_id BIGINT NOT NULL REFERENCES scholarships(id),
    valid_from DATE NOT NULL,
    valid_to DATE,
    assigned_by BIGINT REFERENCES users(id),
    assigned_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP,
    revoked_by BIGINT REFERENCES users(id),
    revoke_reason VARCHAR(500),
    CONSTRAINT student_scholarships_dates_check CHECK (valid_to IS NULL OR valid_to >= valid_from)
);
CREATE UNIQUE INDEX student_scholarships_open_uq ON student_scholarships (student_id, scholarship_id)
    WHERE revoked_at IS NULL;

-- A replaced plan is kept and marked, never overwritten.
CREATE TABLE installments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
    sequence INTEGER NOT NULL,
    due_date DATE NOT NULL,
    amount NUMERIC(10, 2) NOT NULL CHECK (amount > 0),
    created_by BIGINT REFERENCES users(id),
    created_at TIMESTAMP NOT NULL,
    superseded_at TIMESTAMP
);
CREATE UNIQUE INDEX installments_open_uq ON installments (invoice_id, sequence) WHERE superseded_at IS NULL;
CREATE INDEX idx_installments_invoice ON installments (invoice_id);

CREATE TABLE payment_reminders (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
    due_date DATE NOT NULL,
    kind VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT payment_reminders_once_uq UNIQUE (invoice_id, due_date, kind)
);

CREATE INDEX idx_payments_paid_date ON payments (paid_date);
CREATE INDEX idx_payments_reference ON payments (UPPER(reference)) WHERE reference IS NOT NULL;
