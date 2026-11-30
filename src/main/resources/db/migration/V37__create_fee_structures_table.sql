CREATE TABLE fee_structures (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    grade_level INTEGER NOT NULL,
    term_id BIGINT NOT NULL REFERENCES terms(id),
    description VARCHAR(255) NOT NULL,
    amount NUMERIC(10, 2) NOT NULL
);
