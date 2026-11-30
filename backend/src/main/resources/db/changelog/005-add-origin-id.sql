--liquibase formatted sql

--changeset lumo:005-add-origin-id
ALTER TABLE transactions
    ADD COLUMN IF NOT EXISTS origin_id UUID REFERENCES beneficiaries(id);

ALTER TABLE recurring_transactions
    ADD COLUMN IF NOT EXISTS origin_id UUID REFERENCES beneficiaries(id);

CREATE INDEX IF NOT EXISTS idx_transactions_origin_id
    ON transactions (origin_id)
    WHERE origin_id IS NOT NULL;
