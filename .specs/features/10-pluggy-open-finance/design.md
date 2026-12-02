# Pluggy Open Finance Integration Design

**Spec**: `.specs/features/10-pluggy-open-finance/spec.md`
**Context**: `.specs/features/10-pluggy-open-finance/context.md`
**Status**: Approved

---

## Architecture Overview

### Approach Exploration (Complex Scope)

Duas abordagens viáveis atendem ao mesmo escopo aprovado em `spec.md`:

1. **Abordagem 1 (Recomendada — Bounded Context `openfinance` dedicado + Espelho normalizado como fonte única da Inbox + `java.net.http.HttpClient` + Executor leve com coalescência por item)**:
   - Isola 100% da modelagem Open Finance nos pacotes `domain/openfinance`, `application/openfinance` e `infrastructure/openfinance` (`AD-003`), comunicando-se com o núcleo financeiro apenas via ports explícitos (`CreateMonthlyBudgetUseCase`, `TransactionRepository`, `OpenFinanceUnlinkPort` em `DeleteTransactionUseCase`).
   - O estado de revisão (`inbox_status`, `linked_transaction_id`) vive diretamente em `bank_transactions` (para contas `BANK`) e em `credit_card_bills` (para faturas consolidadas de `CREDIT_CARD`), eliminando tabelas polimórficas redundantes e risco de dessincronização quando uma fatura aberta atualiza ou fecha.
   - Usa JDK `java.net.http.HttpClient` + Jackson (mesmo padrão validado em `GoogleOAuthHttpClient`), mantendo footprint compatível com a VPS de 1 GB RAM (`-Xmx220m`, `AD-013`) sem novas dependências Quarkus.
   - Webhooks executam assincronamente em pool dedicado de 2 threads com máquina de estado por `itemId` (`IDLE` → `RUNNING` → `RUNNING_RESYNC_QUEUED`), garantindo resposta `200 OK` imediata sem bloqueio e coalescendo rajadas de eventos sem perda nem duplicação.

2. **Abordagem 2 (Alternativa — Tabela polimórfica separada `open_finance_inbox_items` + `quarkus-rest-client-jackson`)**:
   - Separa itens da Inbox em uma tabela dedicada apontando por `(source_type, source_id)` para `bank_transactions` e `credit_card_bills`.
   - **Trade-offs negativos**: exige sincronizar duas tabelas a cada atualização de fatura aberta ou exclusão na Pluggy (risco de drift), aumenta número de joins/índices e adiciona a extensão `quarkus-rest-client-jackson` ao classpath/memória da VPS.

**Decisão**: adotar a **Abordagem 1** (registrada em `.specs/STATE.md` como `AD-015`).

### Component & Flow Diagrams

```mermaid
flowchart TD
    User["Usuário (Angular v22 + ZardUI)"] -->|Cookies HttpOnly| API["REST API /api/v1/open-finance/**"]
    User -->|Modal OAuth/MeuPluggy| Widget["pluggy-connect-sdk"]
    Widget -->|onSuccess itemId| API
    PluggyWH["Pluggy Webhooks"] -->|POST + X-Pluggy-Signature| WHRes["PluggyWebhookResource"]
    WHRes -->|HMAC-SHA256 + 5m check| WHUC["ProcessPluggyWebhookUseCase"]
    WHUC -->|Async Coalesced| SyncUC["SyncBankItemUseCase"]
    API --> ConnUC["Connections / ConnectToken / Items UseCases"]
    API --> SyncUC
    API --> InboxUC["Inbox Import / Reconcile / Ignore UseCases"]
    API --> CatUC["Pluggy Category Mapping UseCases"]
    SyncUC -->|X-API-KEY + /v2/transactions + /bills| PluggyAPI["https://api.pluggy.ai"]
    SyncUC --> OFDB[("PostgreSQL: Open Finance Tables")]
    InboxUC -->|Find/Create Budget + Transaction| CoreUC["MonthlyBudget & Transaction Core"]
    CoreUC --> CoreDB[("PostgreSQL: monthly_budgets / transactions")]
    DelTx["DeleteTransactionUseCase"] -->|OpenFinanceUnlinkPort| OFDB
```

```mermaid
sequenceDiagram
    participant Pluggy as Pluggy Cloud
    participant WH as PluggyWebhookResource
    participant Verifier as HmacWebhookVerifier
    participant Dispatcher as InMemoryAsyncSyncDispatcher
    participant Sync as SyncBankItemUseCase
    participant DB as PostgreSQL

    Pluggy->>WH: POST /api/v1/open-finance/webhooks/pluggy/{connectionId} (raw body + X-Pluggy-Signature)
    WH->>DB: Carrega PluggyConnection e descriptografa webhookSecret (AES-256-GCM)
    WH->>Verifier: verify(header, rawBody, secret, now)
    alt Assinatura ausente, inválida, expirada (>5m) ou secret ausente
        WH-->>Pluggy: 401 Unauthorized (application/problem+json)
    else Assinatura válida
        WH->>DB: Registra eventId (idempotente)
        WH->>Dispatcher: dispatchItemSync(connectionId, externalItemId)
        WH-->>Pluggy: 200 OK
        Dispatcher->>Sync: syncItem(connectionId, externalItemId, triggerRemote=false)
        Sync->>Pluggy: GET /accounts, GET /v2/transactions (cursor after), GET /bills, GET /bills/{id}/transactions
        Sync->>DB: Upsert contas, faturas, transações + atualiza Transaction ESTIMATED de fatura aberta
    end
```

```mermaid
stateDiagram-v2
    [*] --> NOT_ELIGIBLE : syncToInbox=false ou amount<=0 ou compra individual de cartao
    [*] --> PENDING_REVIEW : Transacao BANK (>0) ou Fatura CREDIT_CARD (>0)
    PENDING_REVIEW --> IMPORTED : Importar (cria Transaction + Budget se ausente)
    PENDING_REVIEW --> RECONCILED : Conciliar (atualiza Transaction existente)
    PENDING_REVIEW --> IGNORED : Ignorar
    IGNORED --> PENDING_REVIEW : Restaurar
    IMPORTED --> PENDING_REVIEW : Transaction vinculada excluida no MonthlyBudget
    RECONCILED --> PENDING_REVIEW : Transaction vinculada excluida no MonthlyBudget
```

---

## Code Reuse Analysis

### Existing Components to Leverage

| Component | Location | How to Use |
| --- | --- | --- |
| `@Command` / `@Query` stereotypes | `backend/src/main/java/io/github/tiaggofg/lumo/application/stereotype/` | Anotar todos os novos Use Cases e Queries do contexto `openfinance` mantendo conformidade com `CleanArchitectureArchTest`. |
| `AggregateRoot`, `Money`, `CompetenceMonth`, `Installment` | `backend/src/main/java/io/github/tiaggofg/lumo/domain/shared/` | Reutilizar value objects de domínio e invariantes financeiras (evitando reimplementar `CompetenceMonth` ou `Money`). |
| `GoogleOAuthHttpClient` + `StubGoogleOAuthClient` | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/auth/` | Replicar o padrão de `java.net.http.HttpClient` com timeout explícito, zero dependências extras e stub CDI para testes de integração. |
| `CreateMonthlyBudgetUseCase` | `backend/src/main/java/io/github/tiaggofg/lumo/application/budget/CreateMonthlyBudgetUseCase.java` | Invocar quando o usuário importar um item da Inbox para um mês ainda sem `MonthlyBudget`, garantindo materialização de recorrências (`AD-006`). |
| `DeleteTransactionUseCase` | `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/DeleteTransactionUseCase.java` | Injetar `OpenFinanceUnlinkPort` para devolver itens `IMPORTED`/`RECONCILED` a `PENDING_REVIEW` quando o usuário excluir a `Transaction` no orçamento. |
| `ProblemDetailExceptionMapper` | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/error/ProblemDetailExceptionMapper.java` | Estender com mapeamentos RFC 9457 para `OpenFinanceUnavailableException` (`503`), `InvalidWebhookSignatureException` (`401`) e `PluggyGatewayException` (`429`/`502`/`504`). |
| `AuthRequestFilter` | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthRequestFilter.java` | Liberar estritamente `POST /api/v1/open-finance/webhooks/pluggy/{uuid}` da checagem de cookie `lumo_access`, deixando a autenticação por conta do `X-Pluggy-Signature`. |
| ZardUI primitives + `ToastService` | `frontend/src/app/shared/ui/` | Construir 100% da UI de `/open-finance` com `z-button`, `z-dialog`, `z-confirm-dialog`, `z-select`, `z-input`, `z-input-number`, `z-checkbox`, `z-date-picker`, `z-month-picker`, `z-badge`, `z-tooltip`. |
| `CatalogStoreService` & `BudgetsStoreService` | `frontend/src/app/features/catalog/`, `frontend/src/app/features/budgets/` | Reutilizar listas de categorias/beneficiários ativos nos modais da Inbox e configuração de contas, e invalidar/recarregar orçamentos após importação/conciliação. |

### Integration Points

| System | Integration Method |
| --- | --- |
| Pluggy REST API (`https://api.pluggy.ai`) | `PluggyHttpClient` via `java.net.http.HttpClient`: `POST /auth`, `POST /connect_token`, `GET /items/{id}`, `PATCH /items/{id}`, `GET /accounts?itemId=`, `GET /v2/transactions?accountId=&dateFrom=&after=`, `GET /bills?accountId=`, `GET /bills/{billId}/transactions`, `GET /categories`. |
| Pluggy Connect Widget (`pluggy-connect-sdk`) | `PluggyConnectWidgetService` no Angular inicializando modal com `connectToken` gerado no backend; callback `onSuccess` registra o `itemId` e dispara sincronização. |
| Pluggy Webhooks | `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` validado com HMAC-SHA256 sobre `<t>.<raw body>` e janela de 5 min. |
| PostgreSQL (`lumo_db`) | Novas tabelas via Liquibase `006-create-open-finance-schema.sql` e `007-seed-pluggy-category-mappings.sql`; referência `linked_transaction_id -> transactions(id) ON DELETE SET NULL` e `default_beneficiary_id -> beneficiaries(id) ON DELETE SET NULL`. |
| Deploy Produção (`AD-013`) | Variáveis opcionais `LUMO_OPEN_FINANCE_ENCRYPTION_KEY` e `LUMO_BACKEND_PUBLIC_URL` adicionadas aos arquivos `docker-compose*.yml`. |

---

## Components

### 1. Open Finance Domain Core
- **Purpose**: Encapsular invariantes de conexões, itens bancários, contas, faturas, transações espelho, classificação heurística e ranqueamento de conciliação em Java puro (`AD-003`).
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/openfinance/`
- **Interfaces**:
  - `PluggyConnection`, `BankItem`, `BankAccount`, `CreditCardBill`, `BankTransaction`, `PluggyCategory`, `PluggyCategoryMapping`
  - `InboxHeuristicClassifier.classify(BankTransaction tx, List<BankTransaction> peerTransactions, List<CreditCardBill> bills): InboxHeuristicHint`
  - `ReconciliationCandidateScorer.rank(InboxItemSnapshot item, List<BudgetTransactionCandidate> candidates): List<RankedReconciliationCandidate>`
  - Repository ports (`PluggyConnectionRepository`, `BankItemRepository`, `BankAccountRepository`, `CreditCardBillRepository`, `BankTransactionRepository`, `PluggyCategoryRepository`, `PluggyCategoryMappingRepository`, `PluggyWebhookEventRepository`)
- **Dependencies**: Apenas JDK + `domain.shared` + `domain.transaction.TransactionType`.
- **Reuses**: `AggregateRoot`, `DomainValidationException`, `BusinessRuleViolationException`, `ResourceConflictException`, `ResourceNotFoundException`.

### 2. Security & Pluggy Gateway Adapters
- **Purpose**: Criptografar segredos Pluggy em repouso (`AES-256-GCM`), verificar assinaturas de Webhook (`HMAC-SHA256`) e executar chamadas HTTP resilientes à Pluggy API.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/openfinance/`
- **Interfaces**:
  - `AesGcmSecretCipherAdapter` (`SecretCipherPort`): `isConfigured()`, `encrypt(plaintext)`, `decrypt(ciphertext)`
  - `HmacPluggyWebhookSignatureVerifier` (`WebhookSignatureVerifierPort`): `verify(header, rawBody, secret, now)`
  - `PluggyHttpClient` (`PluggyClientPort`): todos os endpoints oficiais da Pluggy com timeout de 15s e tratamento de `401`/`403`/`429`/`5xx`
  - `InMemoryAsyncSyncDispatcher` (`AsyncSyncDispatcherPort`): pool fixo de 2 daemon threads + coalescência por `(connectionId, externalItemId)`
- **Dependencies**: `OpenFinanceConfig`, `ObjectMapper`, `Clock`.
- **Reuses**: Padrão de `GoogleOAuthHttpClient`.

### 3. Open Finance Sync & Webhook Use Cases
- **Purpose**: Orquestrar cache de `apiKey`, sincronização paginada de contas/transações/faturas, consolidação da fatura aberta, atualização controlada de `Transaction` `ESTIMATED` e processamento idempotente de Webhooks.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/`
- **Interfaces**:
  - `ManagePluggyConnectionUseCase`, `CreatePluggyConnectTokenUseCase`, `LinkBankItemUseCase`
  - `PluggyApiKeyCacheService`: cache em memória por `connectionId` (renovação preventiva aos 105 min + retry único em `401`)
  - `SyncBankItemUseCase`: `syncItem(UUID bankItemId, boolean allowRemoteRefresh)` e `syncAllActiveItems()` (isolamento de falhas por item)
  - `ProcessPluggyWebhookUseCase`: `process(UUID connectionId, String signatureHeader, byte[] rawBody)`
- **Dependencies**: Domain repositories, `PluggyClientPort`, `SecretCipherPort`, `WebhookSignatureVerifierPort`, `AsyncSyncDispatcherPort`, `TransactionRepository`, `Clock`.
- **Reuses**: `@Command`, `@Query`, `Transaction.updateDetails` / `confirmEstimate` (respeitando imutabilidade de `SETTLED`).

### 4. Inbox, Reconciliation & Category Mapping Use Cases
- **Purpose**: Implementar consultas filtradas (com busca sem acentos no backend — todas as regras de filtragem, busca, ordenação e contagem rodam em camada coberta por testes automatizados), importação individual/lote, conciliação com `MonthlyBudget` e De/Para de categorias.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/`
- **Interfaces**:
  - `GetOpenFinanceOverviewQuery`, `GetCreditCardDetailQuery`, `ListInboxItemsQuery`, `FindReconciliationCandidatesQuery`
  - `ImportInboxItemUseCase` (`importSingle`, `importBatch`)
  - `ReconcileInboxItemUseCase` (`reconcile`)
  - `IgnoreAndRestoreInboxItemUseCase` (`ignoreSingle`, `ignoreBatch`, `restore`)
  - `UpdateBankAccountConfigUseCase`, `SyncPluggyCategoriesUseCase`, `ManagePluggyCategoryMappingUseCase`
- **Dependencies**: `MonthlyBudgetRepository`, `CreateMonthlyBudgetUseCase`, `TransactionRepository`, `CategoryRepository`, `BeneficiaryRepository`, `OpenFinanceReadModelPort`.
- **Reuses**: `CreateMonthlyBudgetUseCase`, `Transaction.createManual`, `CatalogReferenceValidator`.

### 5. REST Resources & Persistence Adapters
- **Purpose**: Expor endpoints `/api/v1/open-finance/**` com validação Bean Validation e RFC 9457, além dos repositórios Hibernate ORM e Read Model SQL/JPQL.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/openfinance/` e `infrastructure/persistence/openfinance/`
- **Interfaces**:
  - `PluggyConnectionResource`, `PluggyWebhookResource`, `BankAccountResource`, `OpenFinanceInboxResource`, `PluggyCategoryMappingResource`
  - `Jpa*Repository` adapters + `OpenFinanceReadModelAdapter` + `OpenFinanceUnlinkAdapter`
- **Dependencies**: `EntityManager`, Use Cases, `AuthRequestFilter`, `ProblemDetailExceptionMapper`.
- **Reuses**: Padrão de `BudgetResource`, `TransactionResource`, `BudgetReadModelAdapter`.

### 6. Frontend Open Finance Feature (`/open-finance`)
- **Purpose**: Disponibilizar interface responsiva (`390px` e `1280px+`) para gerenciar conexões (manual + Widget `pluggy-connect-sdk`), visualizar saldos e detalhamento de faturas de cartão, operar a Caixa de Entrada e configurar De/Para de categorias.
- **Location**: `frontend/src/app/features/open-finance/`
- **Interfaces**:
  - `OpenFinanceApiService`, `OpenFinanceStoreService`, `PluggyConnectWidgetService`
  - `OpenFinancePageComponent` (container de abas + badge `pendingInboxCount`)
  - `OpenFinanceAccountsTabComponent` + `CreditCardDetailDrawerComponent`
  - `OpenFinanceInboxTabComponent` + `InboxImportDialogComponent` + `InboxReconcileDialogComponent`
  - `OpenFinanceCategoriesTabComponent`
  - `OpenFinanceConnectionsTabComponent`
- **Dependencies**: `HttpClient`, `CatalogStoreService`, `BudgetsStoreService`, `ToastService`, `pluggy-connect-sdk`.
- **Reuses**: Todos os componentes ZardUI em `frontend/src/app/shared/ui/` e `AppShellComponent`.

---

## Data Models

### Persistence Schema (`006-create-open-finance-schema.sql`)

```mermaid
erDiagram
    PLUGGY_CONNECTIONS ||--o{ BANK_ITEMS : owns
    PLUGGY_CONNECTIONS ||--o{ PLUGGY_WEBHOOK_EVENTS : receives
    BENEFICIARIES ||--o{ PLUGGY_CONNECTIONS : default_for
    BANK_ITEMS ||--o{ BANK_ACCOUNTS : contains
    BENEFICIARIES ||--o{ BANK_ACCOUNTS : default_for
    BANK_ACCOUNTS ||--o{ CREDIT_CARD_BILLS : generates
    BANK_ACCOUNTS ||--o{ BANK_TRANSACTIONS : records
    CREDIT_CARD_BILLS ||--o{ BANK_TRANSACTIONS : groups
    TRANSACTIONS ||--o{ CREDIT_CARD_BILLS : linked_to
    TRANSACTIONS ||--o{ BANK_TRANSACTIONS : linked_to
    PLUGGY_CATEGORIES ||--o| PLUGGY_CATEGORY_MAPPINGS : maps_to
    CATEGORIES ||--o{ PLUGGY_CATEGORY_MAPPINGS : target
```

#### Principais Tabelas e Constraints

- **`pluggy_connections`**:
  - `id UUID PK`, `label VARCHAR(80) NOT NULL`, `client_id UUID NOT NULL`, `client_secret_enc TEXT NOT NULL`, `webhook_secret_enc TEXT NULL`, `default_beneficiary_id UUID NULL REFERENCES beneficiaries(id) ON DELETE SET NULL`, `active BOOLEAN NOT NULL DEFAULT TRUE`, `created_at TIMESTAMPTZ NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
  - Índice único: `UNIQUE (client_id)` (`uq_pluggy_connections_client_id`).
- **`bank_items`**:
  - `id UUID PK`, `pluggy_connection_id UUID NOT NULL REFERENCES pluggy_connections(id) ON DELETE CASCADE`, `external_item_id VARCHAR(64) NOT NULL`, `connector_id INTEGER NULL`, `connector_name VARCHAR(120) NOT NULL`, `execution_status VARCHAR(32) NOT NULL`, `last_synced_at TIMESTAMPTZ NULL`, `last_remote_trigger_at TIMESTAMPTZ NULL`, `last_error_message VARCHAR(500) NULL`, `created_at TIMESTAMPTZ NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
  - Índice único: `UNIQUE (pluggy_connection_id, external_item_id)` (`uq_bank_items_conn_ext`).
- **`bank_accounts`**:
  - `id UUID PK`, `bank_item_id UUID NOT NULL REFERENCES bank_items(id) ON DELETE CASCADE`, `external_account_id VARCHAR(64) NOT NULL`, `account_type VARCHAR(16) NOT NULL` (`BANK`, `CREDIT`), `subtype VARCHAR(32) NOT NULL` (`CHECKING_ACCOUNT`, `SAVINGS_ACCOUNT`, `CREDIT_CARD`), `name VARCHAR(140) NOT NULL`, `custom_name VARCHAR(80) NULL`, `number_mask VARCHAR(32) NULL`, `currency_code VARCHAR(8) NOT NULL DEFAULT 'BRL'`, `balance NUMERIC(14,2) NOT NULL DEFAULT 0`, `credit_limit NUMERIC(14,2) NULL`, `available_credit_limit NUMERIC(14,2) NULL`, `balance_close_date DATE NULL`, `balance_due_date DATE NULL`, `default_beneficiary_id UUID NULL REFERENCES beneficiaries(id) ON DELETE SET NULL`, `sync_to_inbox BOOLEAN NOT NULL DEFAULT TRUE`, `created_at TIMESTAMPTZ NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
  - Índice único: `UNIQUE (bank_item_id, external_account_id)` (`uq_bank_accounts_item_ext`).
- **`credit_card_bills`**:
  - `id UUID PK`, `bank_account_id UUID NOT NULL REFERENCES bank_accounts(id) ON DELETE CASCADE`, `external_bill_id VARCHAR(64) NOT NULL`, `status VARCHAR(16) NOT NULL` (`OPEN`, `CLOSED`, `PAID`), `due_date DATE NOT NULL`, `close_date DATE NULL`, `total_amount NUMERIC(14,2) NOT NULL`, `inbox_status VARCHAR(24) NOT NULL` (`PENDING_REVIEW`, `IMPORTED`, `RECONCILED`, `IGNORED`, `NOT_ELIGIBLE`), `linked_transaction_id UUID NULL REFERENCES transactions(id) ON DELETE SET NULL`, `created_at TIMESTAMPTZ NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
  - Índice único: `UNIQUE (bank_account_id, external_bill_id)` (`uq_cc_bills_account_ext`).
  - Índices: `idx_cc_bills_inbox_due (inbox_status, due_date DESC)` e índice parcial `idx_cc_bills_linked_tx (linked_transaction_id) WHERE linked_transaction_id IS NOT NULL`.
- **`bank_transactions`**:
  - `id UUID PK`, `bank_account_id UUID NOT NULL REFERENCES bank_accounts(id) ON DELETE CASCADE`, `credit_card_bill_id UUID NULL REFERENCES credit_card_bills(id) ON DELETE SET NULL`, `external_transaction_id VARCHAR(64) NOT NULL`, `direction VARCHAR(16) NOT NULL` (`DEBIT`, `CREDIT`), `bank_status VARCHAR(16) NOT NULL` (`PENDING`, `POSTED`), `transaction_date DATE NOT NULL`, `description VARCHAR(500) NOT NULL`, `merchant_name VARCHAR(200) NULL`, `amount NUMERIC(14,2) NOT NULL`, `pluggy_category_id VARCHAR(32) NULL`, `pluggy_category_name VARCHAR(120) NULL`, `installment_number INTEGER NULL`, `total_installments INTEGER NULL`, `heuristic_hint VARCHAR(40) NOT NULL DEFAULT 'NONE'`, `inbox_status VARCHAR(24) NOT NULL`, `linked_transaction_id UUID NULL REFERENCES transactions(id) ON DELETE SET NULL`, `deleted_at_provider BOOLEAN NOT NULL DEFAULT FALSE`, `created_at TIMESTAMPTZ NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
  - Índice único: `UNIQUE (bank_account_id, external_transaction_id)` (`uq_bank_tx_account_ext`).
  - Índices: `idx_bank_tx_inbox_date (inbox_status, transaction_date DESC)`, `idx_bank_tx_bill_date (credit_card_bill_id, transaction_date DESC)`, `idx_bank_tx_linked_tx (linked_transaction_id) WHERE linked_transaction_id IS NOT NULL`.
- **`pluggy_categories` & `pluggy_category_mappings`**:
  - `pluggy_categories`: `id VARCHAR(32) PK`, `description VARCHAR(120) NOT NULL`, `description_translated VARCHAR(120) NOT NULL`, `parent_id VARCHAR(32) NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
  - `pluggy_category_mappings`: `pluggy_category_id VARCHAR(32) PK REFERENCES pluggy_categories(id) ON DELETE CASCADE`, `lumo_category_id UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE`, `updated_at TIMESTAMPTZ NOT NULL`.
- **`pluggy_webhook_events`**:
  - `id UUID PK`, `pluggy_connection_id UUID NOT NULL REFERENCES pluggy_connections(id) ON DELETE CASCADE`, `event_id VARCHAR(120) NOT NULL`, `event_type VARCHAR(64) NOT NULL`, `external_item_id VARCHAR(64) NULL`, `received_at TIMESTAMPTZ NOT NULL`.
  - Índice único: `UNIQUE (pluggy_connection_id, event_id)` (`uq_webhook_events_conn_event`).

### REST API Contract (`/api/v1/open-finance`)

| Method | Endpoint | Access | Summary |
| --- | --- | --- | --- |
| `GET` | `/api/v1/open-finance/connections` | `lumo_access` | Lista conexões (`encryptionConfigured`, `webhookUrl`, `hasWebhookSecret`, `items[]`; sem segredos). |
| `POST` | `/api/v1/open-finance/connections` | `lumo_access` | Valida via Pluggy `/auth`, criptografa segredos e cria conexão (`201`, `400`, `409`, `422`, `503`). |
| `PUT` | `/api/v1/open-finance/connections/{id}` | `lumo_access` | Atualiza conexão preservando segredos omitidos (`200`, `404`, `422`, `503`). |
| `DELETE` | `/api/v1/open-finance/connections/{id}` | `lumo_access` | Remove conexão e espelho Open Finance preservando `MonthlyBudget` (`204`, `404`). |
| `POST` | `/api/v1/open-finance/connections/{id}/connect-token` | `lumo_access` | Emite `connectToken` (opcional `?itemId=` para `updateItem`) (`200`, `404`, `502`, `503`). |
| `POST` | `/api/v1/open-finance/connections/{id}/items` | `lumo_access` | Vincula `itemId`, valida em `GET /items/{id}` e dispara sync inicial (`201`, `400`, `404`, `409`, `502`). |
| `DELETE` | `/api/v1/open-finance/items/{itemId}` | `lumo_access` | Remove item e espelho Open Finance preservando `MonthlyBudget` (`204`, `404`). |
| `POST` | `/api/v1/open-finance/items/{itemId}/sync` | `lumo_access` | Sincroniza item sob demanda respeitando cooldown de 5 min em `PATCH /items/{id}` (`200`, `404`, `409`, `429`, `502`, `504`). |
| `POST` | `/api/v1/open-finance/sync` | `lumo_access` | Sincroniza todos os itens ativos com isolamento de falhas parciais (`200` com resumo por item). |
| `POST` | `/api/v1/open-finance/webhooks/pluggy/{connectionId}` | `X-Pluggy-Signature` | Recebe eventos Pluggy validando HMAC-SHA256 + janela 5 min (`200`, `401`). |
| `GET` | `/api/v1/open-finance/overview` | `lumo_access` | Saldo consolidado, lista de contas `BANK`, cartões `CREDIT_CARD` e `pendingInboxCount`. |
| `PATCH` | `/api/v1/open-finance/accounts/{accountId}` | `lumo_access` | Edita `customName`, `defaultBeneficiaryId` e `syncToInbox` (`200`, `400`, `404`). |
| `GET` | `/api/v1/open-finance/accounts/{accountId}/credit-card` | `lumo_access` | Detalhe do cartão: lista de faturas (`OPEN` primeiro) e compras da fatura selecionada (`?billId=&search=`). |
| `GET` | `/api/v1/open-finance/inbox` | `lumo_access` | Lista Inbox filtrável (`?status=&accountId=&sourceType=&competenceMonth=&search=`) + `pendingCount`. |
| `GET` | `/api/v1/open-finance/inbox/{sourceType}/{id}/candidates` | `lumo_access` | Candidatos ranqueados do `MonthlyBudget` do mês alvo para conciliação (`?competenceMonth=` opcional). |
| `POST` | `/api/v1/open-finance/inbox/{sourceType}/{id}/import` | `lumo_access` | Importa item como nova `Transaction` (cria `MonthlyBudget` se ausente) (`201`, `400`, `404`, `409`, `422`). |
| `POST` | `/api/v1/open-finance/inbox/batch-import` | `lumo_access` | Importa múltiplos itens `PENDING_REVIEW` com relatório por item (`200`). |
| `POST` | `/api/v1/open-finance/inbox/{sourceType}/{id}/reconcile` | `lumo_access` | Concilia item com `Transaction` existente (`200`, `404`, `409`, `422`). |
| `PATCH` | `/api/v1/open-finance/inbox/{sourceType}/{id}/ignore` | `lumo_access` | Marca item `PENDING_REVIEW` como `IGNORED` (`200`, `404`, `409`). |
| `POST` | `/api/v1/open-finance/inbox/batch-ignore` | `lumo_access` | Ignora lote de itens `PENDING_REVIEW` (`200`). |
| `PATCH` | `/api/v1/open-finance/inbox/{sourceType}/{id}/restore` | `lumo_access` | Restaura item `IGNORED` para `PENDING_REVIEW` (`200`, `404`, `409`). |
| `GET` | `/api/v1/open-finance/category-mappings` | `lumo_access` | Lista categorias Pluggy PT-BR e respectivos mapeamentos (`?search=`). |
| `POST` | `/api/v1/open-finance/categories/sync` | `lumo_access` | Sincroniza catálogo `GET /categories` da Pluggy usando primeira conexão ativa (`200`, `422`, `502`). |
| `PUT` | `/api/v1/open-finance/category-mappings/{pluggyCategoryId}` | `lumo_access` | Cria/atualiza De/Para para categoria ativa do Lumo (`200`, `400`, `404`). |
| `DELETE` | `/api/v1/open-finance/category-mappings/{pluggyCategoryId}` | `lumo_access` | Remove De/Para (`204`, `404`). |

---

## Error Handling Strategy

| Error Scenario | Handling | User Impact |
| --- | --- | --- |
| `LUMO_OPEN_FINANCE_ENCRYPTION_KEY` ausente ou < 32 bytes em `%prod` | `AesGcmSecretCipherAdapter` lança `OpenFinanceUnavailableException` → `503 Service Unavailable` RFC 9457; restante do Lumo opera normalmente. | Banner informativo na aba `Conexões` orientando configurar a variável no Portainer; login e orçamentos continuam íntegros. |
| `clientId`/`clientSecret` rejeitados pela Pluggy (`401`/`403` em `/auth`) | `ManagePluggyConnectionUseCase` lança `BusinessRuleViolationException` → `422 Unprocessable Entity` sem persistir no banco. | Mensagem inline clara no formulário de conexão indicando credenciais inválidas. |
| `X-Pluggy-Signature` ausente, adulterada, expirada (> 5 min) ou `webhookSecret` não configurado | `PluggyWebhookResource` lança `InvalidWebhookSignatureException` → `401 Unauthorized` + log estruturado sem corpo sensível. | Pluggy recebe `401` e nenhum dado interno é alterado. |
| Pluggy `429 Too Many Requests` / `5xx` / timeout (> 15s) | `PluggyHttpClient` lança `PluggyGatewayException` → `429` (com `Retry-After`) / `502` / `504`; em sync global isola a falha por item e persiste `lastErrorMessage`. | Toast de erro amigável no sync unitário ou badge de alerta no item específico no sync global; dados em cache permanecem visíveis. |
| Sincronização manual concorrente para o mesmo `itemId` | Guarda de concorrência lança `ResourceConflictException` → `409 Conflict`. | Toast informando que a sincronização desse banco já está em andamento. |
| Duplo clique ou retry ao importar/conciliar item já resolvido | Domínio (`markImported`/`markReconciled`) lança `ResourceConflictException` → `409 Conflict`. | Impossível gerar transações duplicadas no `MonthlyBudget`; UI recarrega lista da Inbox. |
| `Transaction` vinculada excluída na tela de Orçamentos | `DeleteTransactionUseCase` aciona `OpenFinanceUnlinkPort` dentro da mesma transação `@Command`. | Item bancário/fatura volta automaticamente para `PENDING_REVIEW` na Inbox. |
| Fechamento/erro do Widget `pluggy-connect-sdk` (`onClose`/`onError`) | `PluggyConnectWidgetService` resolve estado cancelado/erro sem chamar `POST /items`. | Toast informativo sem criar item órfão. |

---

## Risks & Concerns

| Concern | Location (file:line) | Impact | Mitigation |
| --- | --- | --- | --- |
| `AuthRequestFilter` valida `PUBLIC_API_PATHS` por igualdade exata (`Set.contains`), sem suporte a path param | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthRequestFilter.java:57` | Endpoint `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` seria bloqueado com `401` antes de validar `X-Pluggy-Signature`. | Adicionar checagem dedicada estrita em `AuthRequestFilter` apenas para método `POST` casando regex `^/api/v1/open-finance/webhooks/pluggy/[0-9a-fA-F-]{36}$`, mantendo todas as demais rotas sob `lumo_access`. |
| Exclusão de categoria no Lumo (`DeleteCategoryUseCase`) sem conhecer `pluggy_category_mappings` | `backend/src/main/java/io/github/tiaggofg/lumo/application/catalog/` | FK sem `ON DELETE CASCADE` causaria `409` inesperado ao excluir categoria não usada em transações mas mapeada na Pluggy. | Definir `lumo_category_id REFERENCES categories(id) ON DELETE CASCADE` na tabela `pluggy_category_mappings` e filtrar categorias inativas na sugestão da Inbox (`OF-24`). |
| Exclusão de beneficiário no Lumo com vínculo em `pluggy_connections` ou `bank_accounts` | `backend/src/main/java/io/github/tiaggofg/lumo/application/catalog/` | Poderia bloquear exclusão de beneficiário nunca usado em lançamentos reais. | Definir `default_beneficiary_id REFERENCES beneficiaries(id) ON DELETE SET NULL` em `pluggy_connections` e `bank_accounts`. |
| Consumo de memória na VPS de 1 GB RAM (`-Xmx220m`) durante sync de contas antigas | `docker-compose.prod.amd64.yml:26` | Paginação ilimitada de anos de histórico poderia causar `OutOfMemoryError`. | Janela inicial fixa de 90 dias, processamento página a página (flush por página), teto defensivo de 20 páginas (10.000 transações) e pool assíncrono limitado a 2 threads. |
| Transição de fatura aberta (`OPEN`) para fechada (`CLOSED`) sem perder vínculo no `MonthlyBudget` | `CreditCardBill` / `SyncBankItemUseCase` | Se o sync criasse uma nova linha ao receber o `billId` real da Pluggy, duplicaria a fatura na Inbox e perderia o vínculo com a `Transaction` `ESTIMATED`. | Ao receber uma fatura fechada da Pluggy cujo `dueDate` coincide (ou está dentro de ±5 dias) com uma fatura sintética `OPEN:*` da mesma conta, promover o registro existente (`promoteOpenToClosed`) atualizando `external_bill_id`, `status`, `total_amount` e `Transaction` vinculada (se ainda `ESTIMATED`). |
| Raw body em JAX-RS para validação HMAC-SHA256 | `PluggyWebhookResource` | Se Jackson desserializar antes de validar assinatura, diferenças de formatação quebram o HMAC (`X-Pluggy-Signature`). | Declarar parâmetro `byte[] rawBody` no método JAX-RS `@POST`, validar HMAC sobre `rawBody` primeiro e só então fazer `objectMapper.readTree(rawBody)`. |
| `pluggy-connect-sdk` em testes unitários e E2E | `frontend/package.json` | Widget externo não deve fazer chamadas reais à internet durante Vitest ou Playwright. | Encapsular `PluggyConnect` atrás de `PluggyConnectWidgetService` injetável (mockado em Vitest e suportando hook determinístico de teste no Playwright). |

---

## Tech Decisions (only non-obvious ones)

| Decision | Choice | Rationale |
| --- | --- | --- |
| Cliente HTTP Pluggy | JDK `java.net.http.HttpClient` + `ObjectMapper` | Mesmo padrão de `GoogleOAuthHttpClient`, zero dependência nova, mínimo consumo de RAM em `-Xmx220m` e testável com `HttpServer` local. |
| Criptografia de segredos em repouso | `AES-256-GCM` com IV aleatório de 12 bytes por valor e chave derivada por SHA-256 de `LUMO_OPEN_FINANCE_ENCRYPTION_KEY` (≥ 32 bytes) | Biblioteca padrão `javax.crypto` (zero dependência externa), autenticação de integridade embutida e rotação facilitada por prefixo `v1:`. |
| Identificação da conexão em Webhooks | `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` | Permite múltiplas aplicações Pluggy/Meu Pluggy na mesma instalação do Lumo, cada qual com seu próprio `webhookSecret` e credenciais. |
| Modelo da fatura aberta (`OPEN`) | Registro sintético `external_bill_id = "OPEN:" + dueDate` promovido in-place ao receber `billId` real no fechamento | Preserva identidade do item na Inbox e o vínculo com `Transaction` `ESTIMATED` sem duplicação durante o ciclo da fatura. |
| Busca sem acentos e ordenação | Executadas no backend (`OpenFinanceReadModelAdapter` usando normalização SQL/Java e ordenação determinística) | Garante que regras de filtragem, busca, ordenação e contagem sejam 100% testáveis na suíte automatizada (`design.md` — *Where the rules run*). |

> Decisão de nível de projeto registrada em `.specs/STATE.md` como **`AD-015`** (pivô permanente de parsers PDF/CSV/OFX para Open Finance via Meu Pluggy, bounded context `openfinance` isolado com Inbox + fatura consolidada + credenciais `AES-256-GCM` + Webhooks HMAC-SHA256).
