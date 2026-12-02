# Modelo de Domínio e Dados

## 1. Diagrama de Classes / Agregados

```mermaid
classDiagram
  class MonthlyBudget {
    +UUID id
    +CompetenceMonth competenceMonth
  }
  class Transaction {
    +UUID id
    +UUID monthlyBudgetId
    +TransactionType type
    +String description
    +Money amount
    +TransactionStatus status
    +LocalDate dueDate
    +LocalDate paymentDate
    +UUID categoryId
    +UUID beneficiaryId
    +UUID originId
    +Installment installment
  }
  class RecurringTransaction {
    +UUID id
    +TransactionType type
    +Money amount
    +RecurrenceAmountType amountType
    +RecurrenceType recurrenceType
    +CompetenceMonth startMonth
    +CompetenceMonth endMonth
    +Integer dueDay
    +UUID categoryId
    +UUID beneficiaryId
    +UUID originId
    +boolean active
    +boolean hasGeneratedTransactions
    +isEligibleFor(CompetenceMonth) boolean
    +materializeFor(UUID, CompetenceMonth, Instant) Transaction
  }
  class Category {
    +UUID id
    +String name
    +TransactionType type
    +String color
    +String icon
    +boolean active
  }
  class Beneficiary {
    +UUID id
    +String name
    +boolean active
  }
  class User {
    +UUID id
    +String googleSub
    +String email
    +String name
    +String avatarUrl
    +boolean active
  }
  class RefreshSession {
    +UUID id
    +UUID userId
    +String tokenHash
    +Instant expiresAt
    +Instant revokedAt
    +isUsableAt(Instant) boolean
  }
  RecurringTransaction ..> Transaction : materializes
  User "1" --> "*" RefreshSession : owns
```

## 2. Modelo de Persistência (ER PostgreSQL)

```mermaid
erDiagram
  USERS ||--o{ REFRESH_SESSIONS : owns
  CATEGORIES ||--o{ TRANSACTIONS : classifies
  BENEFICIARIES ||--o{ TRANSACTIONS : assigns_beneficiary_or_origin
  CATEGORIES ||--o{ RECURRING_TRANSACTIONS : classifies
  BENEFICIARIES ||--o{ RECURRING_TRANSACTIONS : assigns_beneficiary_or_origin
  MONTHLY_BUDGETS ||--o{ TRANSACTIONS : contains
  RECURRING_TRANSACTIONS ||--o{ TRANSACTIONS : materializes
  MONTHLY_BUDGETS ||--o{ RECURRING_OCCURRENCE_EXCLUSIONS : suppresses
  RECURRING_TRANSACTIONS ||--o{ RECURRING_OCCURRENCE_EXCLUSIONS : excluded_from
  PLUGGY_CONNECTIONS ||--o{ BANK_ITEMS : links
  PLUGGY_CONNECTIONS ||--o{ PLUGGY_WEBHOOK_EVENTS : receives
  BANK_ITEMS ||--o{ BANK_ACCOUNTS : syncs
  BANK_ACCOUNTS ||--o{ CREDIT_CARD_BILLS : has_bills
  BANK_ACCOUNTS ||--o{ BANK_TRANSACTIONS : has_transactions
  CREDIT_CARD_BILLS ||--o{ BANK_TRANSACTIONS : groups_card_purchases
  TRANSACTIONS ||--o| BANK_TRANSACTIONS : linked_from
  TRANSACTIONS ||--o| CREDIT_CARD_BILLS : linked_from
  PLUGGY_CATEGORIES ||--o| PLUGGY_CATEGORY_MAPPINGS : maps_to
  CATEGORIES ||--o{ PLUGGY_CATEGORY_MAPPINGS : target_category
```

## 3. Índices e Constraints Principais

- `users`: `UNIQUE (google_sub)` (`uq_users_google_sub`), `UNIQUE (email)` (`uq_users_email`)
- `refresh_sessions`: `UNIQUE (token_hash)` (`uq_refresh_sessions_token_hash`), `FK user_id -> users(id) ON DELETE CASCADE`, índices `idx_refresh_sessions_user_id` e `idx_refresh_sessions_expires_at`

- `categories`: `UNIQUE (LOWER(name), type)`
- `beneficiaries`: `UNIQUE (LOWER(name))`
- `monthly_budgets`: `UNIQUE (competence_month)`, `CHECK (competence_month ~ '^[0-9]{4}-(0[1-9]|1[0-2])$')`
- `transactions`:
  - `uq_transactions_budget_recurring`: índice único parcial `UNIQUE (monthly_budget_id, source_recurring_transaction_id) WHERE source_recurring_transaction_id IS NOT NULL`
  - `idx_transactions_budget_type_status`: `(monthly_budget_id, type, status)`
  - `idx_transactions_budget_order`: `(monthly_budget_id, due_date ASC NULLS LAST, created_at ASC)`
  - `idx_transactions_origin_id`: índice parcial `(origin_id) WHERE origin_id IS NOT NULL` (`origin_id` referencia `beneficiaries(id)` apenas para receitas `INCOME`, também presente em `recurring_transactions`)
- `recurring_occurrence_exclusions`: `PRIMARY KEY (monthly_budget_id, recurring_transaction_id)` com `ON DELETE CASCADE`.
- **Open Finance (`006-create-open-finance-schema.sql` e `007-seed-pluggy-category-mappings.sql`)**:
  - `pluggy_connections`: `UNIQUE (client_id)`, segredos armazenados em `client_secret_enc` e `webhook_secret_enc` (AES-256-GCM `v1:<iv>:<ciphertext>`).
  - `bank_items`: `UNIQUE (pluggy_connection_id, external_item_id)`, `ON DELETE CASCADE`.
  - `bank_accounts`: `UNIQUE (bank_item_id, external_account_id)`, `ON DELETE CASCADE`.
  - `credit_card_bills`: `UNIQUE (bank_account_id, external_bill_id)` (inclui faturas sintéticas `OPEN:<YYYY-MM-DD>` promovidas ao fechar), `linked_transaction_id -> transactions(id) ON DELETE SET NULL`.
  - `bank_transactions`: `UNIQUE (bank_account_id, external_transaction_id)`, `credit_card_bill_id -> credit_card_bills(id) ON DELETE SET NULL`, `linked_transaction_id -> transactions(id) ON DELETE SET NULL`, índice `(inbox_status, transaction_date DESC)` para a Caixa de Entrada.
  - `pluggy_categories` e `pluggy_category_mappings`: catálogo oficial Pluggy e mapeamento 1:1 para `categories(id)` com seed inicial de 17 categorias.
  - `pluggy_webhook_events`: `UNIQUE (pluggy_connection_id, event_id)` garantindo idempotência de webhooks.

## 4. Máquina de Estados (`TransactionStatus`)

```mermaid
stateDiagram-v2
  [*] --> ESTIMATED : Recorrência ESTIMATED ou manual
  [*] --> PENDING : Recorrência FIXED ou manual
  [*] --> SETTLED : Manual já liquidado (preenche paymentDate)
  ESTIMATED --> PENDING : confirm-estimate ou status
  ESTIMATED --> SETTLED : confirm-estimate ou 1-clique (preenche paymentDate)
  PENDING --> SETTLED : 1-clique (preenche paymentDate)
  SETTLED --> PENDING : Reversão (limpa paymentDate)
  SETTLED --> ESTIMATED : Reversão (limpa paymentDate)
```
