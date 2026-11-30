--liquibase formatted sql

--changeset lumo:004-seed-reimbursement-category
INSERT INTO categories (id, name, type, color, icon, active) VALUES
    ('10000000-0000-0000-0000-000000000013', 'Reembolso / Rateio', 'INCOME', '#0EA5E9', 'pi pi-users', TRUE)
ON CONFLICT DO NOTHING;
