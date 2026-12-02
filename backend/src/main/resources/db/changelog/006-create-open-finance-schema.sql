--liquibase formatted sql

--changeset lumo:006-create-open-finance-schema
CREATE TABLE pluggy_connections (
    id UUID PRIMARY KEY,
    label VARCHAR(80) NOT NULL,
    client_id UUID NOT NULL,
    client_secret_enc TEXT NOT NULL,
    webhook_secret_enc TEXT,
    default_beneficiary_id UUID REFERENCES beneficiaries(id) ON DELETE SET NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pluggy_connections_client_id UNIQUE (client_id)
);

CREATE TABLE bank_items (
    id UUID PRIMARY KEY,
    pluggy_connection_id UUID NOT NULL REFERENCES pluggy_connections(id) ON DELETE CASCADE,
    external_item_id VARCHAR(64) NOT NULL,
    connector_id INTEGER,
    connector_name VARCHAR(120) NOT NULL,
    execution_status VARCHAR(32) NOT NULL,
    last_synced_at TIMESTAMPTZ,
    last_remote_trigger_at TIMESTAMPTZ,
    last_error_message VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_bank_items_conn_ext UNIQUE (pluggy_connection_id, external_item_id)
);

CREATE TABLE bank_accounts (
    id UUID PRIMARY KEY,
    bank_item_id UUID NOT NULL REFERENCES bank_items(id) ON DELETE CASCADE,
    external_account_id VARCHAR(64) NOT NULL,
    account_type VARCHAR(16) NOT NULL CHECK (account_type IN ('BANK', 'CREDIT')),
    subtype VARCHAR(32) NOT NULL CHECK (subtype IN ('CHECKING_ACCOUNT', 'SAVINGS_ACCOUNT', 'CREDIT_CARD')),
    name VARCHAR(140) NOT NULL,
    custom_name VARCHAR(80),
    number_mask VARCHAR(32),
    currency_code VARCHAR(8) NOT NULL DEFAULT 'BRL',
    balance NUMERIC(14, 2) NOT NULL DEFAULT 0,
    credit_limit NUMERIC(14, 2),
    available_credit_limit NUMERIC(14, 2),
    balance_close_date DATE,
    balance_due_date DATE,
    default_beneficiary_id UUID REFERENCES beneficiaries(id) ON DELETE SET NULL,
    sync_to_inbox BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_bank_accounts_item_ext UNIQUE (bank_item_id, external_account_id)
);

CREATE TABLE credit_card_bills (
    id UUID PRIMARY KEY,
    bank_account_id UUID NOT NULL REFERENCES bank_accounts(id) ON DELETE CASCADE,
    external_bill_id VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('OPEN', 'CLOSED', 'PAID')),
    due_date DATE NOT NULL,
    close_date DATE,
    total_amount NUMERIC(14, 2) NOT NULL,
    inbox_status VARCHAR(24) NOT NULL CHECK (inbox_status IN ('PENDING_REVIEW', 'IMPORTED', 'RECONCILED', 'IGNORED', 'NOT_ELIGIBLE')),
    linked_transaction_id UUID REFERENCES transactions(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cc_bills_account_ext UNIQUE (bank_account_id, external_bill_id)
);

CREATE INDEX idx_cc_bills_inbox_due
    ON credit_card_bills (inbox_status, due_date DESC);

CREATE INDEX idx_cc_bills_linked_tx
    ON credit_card_bills (linked_transaction_id)
    WHERE linked_transaction_id IS NOT NULL;

CREATE TABLE bank_transactions (
    id UUID PRIMARY KEY,
    bank_account_id UUID NOT NULL REFERENCES bank_accounts(id) ON DELETE CASCADE,
    credit_card_bill_id UUID REFERENCES credit_card_bills(id) ON DELETE SET NULL,
    external_transaction_id VARCHAR(64) NOT NULL,
    direction VARCHAR(16) NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    bank_status VARCHAR(16) NOT NULL CHECK (bank_status IN ('PENDING', 'POSTED')),
    transaction_date DATE NOT NULL,
    description VARCHAR(500) NOT NULL,
    merchant_name VARCHAR(200),
    amount NUMERIC(14, 2) NOT NULL,
    pluggy_category_id VARCHAR(32),
    pluggy_category_name VARCHAR(120),
    installment_number INTEGER,
    total_installments INTEGER,
    heuristic_hint VARCHAR(40) NOT NULL DEFAULT 'NONE',
    inbox_status VARCHAR(24) NOT NULL CHECK (inbox_status IN ('PENDING_REVIEW', 'IMPORTED', 'RECONCILED', 'IGNORED', 'NOT_ELIGIBLE')),
    linked_transaction_id UUID REFERENCES transactions(id) ON DELETE SET NULL,
    deleted_at_provider BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_bank_tx_account_ext UNIQUE (bank_account_id, external_transaction_id)
);

CREATE INDEX idx_bank_tx_inbox_date
    ON bank_transactions (inbox_status, transaction_date DESC);

CREATE INDEX idx_bank_tx_bill_date
    ON bank_transactions (credit_card_bill_id, transaction_date DESC);

CREATE INDEX idx_bank_tx_linked_tx
    ON bank_transactions (linked_transaction_id)
    WHERE linked_transaction_id IS NOT NULL;

CREATE TABLE pluggy_categories (
    id VARCHAR(32) PRIMARY KEY,
    description VARCHAR(120) NOT NULL,
    description_translated VARCHAR(120) NOT NULL,
    parent_id VARCHAR(32),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE pluggy_category_mappings (
    pluggy_category_id VARCHAR(32) PRIMARY KEY REFERENCES pluggy_categories(id) ON DELETE CASCADE,
    lumo_category_id UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE pluggy_webhook_events (
    id UUID PRIMARY KEY,
    pluggy_connection_id UUID NOT NULL REFERENCES pluggy_connections(id) ON DELETE CASCADE,
    event_id VARCHAR(120) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    external_item_id VARCHAR(64),
    received_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_webhook_events_conn_event UNIQUE (pluggy_connection_id, event_id)
);
