ALTER TABLE invoices ADD COLUMN fee_structure_id BIGINT REFERENCES fee_structures(id);
