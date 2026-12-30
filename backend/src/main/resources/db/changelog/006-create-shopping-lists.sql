--liquibase formatted sql

--changeset lumo:006-create-shopping-lists
CREATE TABLE shopping_lists (
    id UUID PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    notes VARCHAR(500),
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'COMPLETED')),
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_shopping_lists_status_completed_at CHECK (
        (status = 'ACTIVE' AND completed_at IS NULL)
        OR (status = 'COMPLETED' AND completed_at IS NOT NULL)
    )
);

CREATE TABLE shopping_list_items (
    id UUID PRIMARY KEY,
    shopping_list_id UUID NOT NULL REFERENCES shopping_lists(id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    quantity NUMERIC(8, 3) NOT NULL CHECK (quantity > 0 AND quantity <= 99999.999),
    unit VARCHAR(16) NOT NULL CHECK (unit IN ('UN', 'KG', 'G', 'L', 'ML', 'PCT', 'CX', 'DZ', 'M', 'PAR')),
    section VARCHAR(60),
    unit_price NUMERIC(10, 2) CHECK (unit_price IS NULL OR (unit_price >= 0 AND unit_price <= 99999999.99)),
    purchased BOOLEAN NOT NULL DEFAULT FALSE,
    notes VARCHAR(300),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_shopping_lists_active_order
    ON shopping_lists (status, updated_at DESC, created_at DESC);

CREATE INDEX idx_shopping_lists_completed_order
    ON shopping_lists (status, completed_at DESC, updated_at DESC);

CREATE INDEX idx_shopping_list_items_list_order
    ON shopping_list_items (shopping_list_id, created_at ASC, id ASC);

CREATE INDEX idx_shopping_list_items_list_purchased
    ON shopping_list_items (shopping_list_id, purchased);
