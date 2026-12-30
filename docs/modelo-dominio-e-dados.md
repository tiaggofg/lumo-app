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
  class ShoppingList {
    +UUID id
    +String title
    +String notes
    +ShoppingListStatus status
    +Instant completedAt
    +Instant createdAt
    +Instant updatedAt
    +ensureActiveForMutation() void
    +complete(Instant) ShoppingList
    +reopen(Instant) ShoppingList
  }
  class ShoppingListItem {
    +UUID id
    +UUID shoppingListId
    +String name
    +BigDecimal quantity
    +ShoppingItemUnit unit
    +String section
    +BigDecimal unitPrice
    +boolean purchased
    +String notes
    +subtotal() Money
    +duplicateFor(UUID, boolean, Instant) ShoppingListItem
  }
  RecurringTransaction ..> Transaction : materializes
  User "1" --> "*" RefreshSession : owns
  ShoppingList "1" --> "*" ShoppingListItem : groups (no financial FK)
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
  SHOPPING_LISTS ||--o{ SHOPPING_LIST_ITEMS : "contains (ON DELETE CASCADE)"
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
- `shopping_lists` (`006-create-shopping-lists.sql`, zero colunas de total persistidas e zero FKs financeiras):
  - `CHECK (status IN ('ACTIVE', 'COMPLETED'))`
  - `chk_shopping_lists_status_completed_at`: `CHECK ((status = 'ACTIVE' AND completed_at IS NULL) OR (status = 'COMPLETED' AND completed_at IS NOT NULL))`
  - Índices `idx_shopping_lists_active_order` `(status, updated_at DESC, created_at DESC)` e `idx_shopping_lists_completed_order` `(status, completed_at DESC, updated_at DESC)`
- `shopping_list_items`:
  - `FK shopping_list_id -> shopping_lists(id) ON DELETE CASCADE`
  - `quantity NUMERIC(8,3)` `CHECK (quantity > 0 AND quantity <= 99999.999)`
  - `unit VARCHAR(16)` `CHECK (unit IN ('UN', 'KG', 'G', 'L', 'ML', 'PCT', 'CX', 'DZ', 'M', 'PAR'))`
  - `section VARCHAR(60)` (nullable texto livre)
  - `unit_price NUMERIC(10,2)` `CHECK (unit_price IS NULL OR (unit_price >= 0 AND unit_price <= 99999999.99))`
  - Índices `idx_shopping_list_items_list_order` `(shopping_list_id, created_at ASC, id ASC)` e `idx_shopping_list_items_list_purchased` `(shopping_list_id, purchased)`

## 4. Máquina de Estados (`TransactionStatus` e `ShoppingListStatus`)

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

```mermaid
stateDiagram-v2
  [*] --> ACTIVE : POST /api/v1/shopping-lists ou duplicate
  ACTIVE --> COMPLETED : PATCH /complete (define completedAt)
  COMPLETED --> ACTIVE : PATCH /reopen (limpa completedAt)
```
