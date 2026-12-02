# Pluggy Open Finance Integration Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, the walk, check_proofs, the Verifier and the screens sub-agent).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

---

**Design**: `.specs/features/10-pluggy-open-finance/design.md`
**Status**: Approved
**Approved**: 2026-12-01 - user: "esta aprovado"
**Build**: `cd backend && ./mvnw test-compile; cd frontend && npm run lint && npm run build`
**Run backend-unit**: `cd backend && ./mvnw test`
**Run backend-it**: `cd backend && ./mvnw verify -DskipUTs`
**Run frontend-unit**: `cd frontend && npm test -- --watch=false`
**Run frontend-e2e**: `cd frontend && npx playwright test e2e/open-finance.spec.ts --reporter=list`

---

## Test Coverage Matrix

> Generated from codebase, project guidelines, and spec - confirm before Execute. Guidelines found: `AGENTS.md`, `.agents/rules/post-implementation-testing.md`, `backend/pom.xml`, `frontend/package.json`, `frontend/angular.json`, `frontend/playwright.config.ts`.

| Code Layer | Required Test Type | Coverage Expectation | Location Pattern | Run Command |
| --- | --- | --- | --- | --- |
| Liquibase SQL Migrations | integration | Schema creation, unique/partial indexes, FKs (`ON DELETE CASCADE`/`SET NULL`) and seed rows verified against PostgreSQL 17 Testcontainers | `backend/src/test/java/**/LiquibaseMigrationIT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT` |
| Backend Domain (`domain.openfinance`) | unit | All branches, invariants, state transitions and heuristics mapped 1:1 to spec ACs and edge cases; pure Java verified by `CleanArchitectureArchTest` | `backend/src/test/java/io/github/tiaggofg/lumo/domain/openfinance/*Test.java` | `cd backend && ./mvnw test` |
| Backend Ports & Config (`OpenFinanceConfig`) | unit | ArchUnit layer rules (`CleanArchitectureArchTest`) and default config property binding verified | `backend/src/test/java/io/github/tiaggofg/lumo/architecture/CleanArchitectureArchTest.java` | `cd backend && ./mvnw test` |
| Backend Infra Adapters (Cipher, Webhook HMAC, Pluggy HTTP, Async Dispatcher) | unit | All branches: encryption/decryption/503 missing key, HMAC valid/invalid/expired/constant-time, HTTP pagination/timeouts/401/429/5xx, webhook coalescing | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/openfinance/*Test.java` | `cd backend && ./mvnw test` |
| Backend Persistence & ReadModel | integration | Upsert deduplication, accent-insensitive search, consolidated balance, unlink on `Transaction` deletion and cascade/preserve behavior against PostgreSQL 17 | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/persistence/openfinance/*IT.java` | `cd backend && ./mvnw verify -DskipUTs` |
| Backend Application Use Cases | unit | All branches: 1:1 to spec ACs and listed edge cases (cooldown, concurrency 409, open bill update without mutating `SETTLED`, auto-budget creation, batch import/ignore) | `backend/src/test/java/io/github/tiaggofg/lumo/application/openfinance/*Test.java` | `cd backend && ./mvnw test` |
| Backend REST Resources & Auth Filter | integration | All `/api/v1/open-finance/**` routes: happy path, auth 401, webhook HMAC 200/401, validation 400/422, conflict 409, RFC 9457 error shapes via RestAssured + `StubPluggyClient` | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/web/openfinance/*IT.java` | `cd backend && ./mvnw verify -DskipUTs` |
| Frontend Services / Store / Components | unit | All public signals, API payloads, widget wrapper callbacks, filters, dialogs, empty/loading/error states and tab interactions via Vitest (`ng test`) | `frontend/src/app/features/open-finance/**/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Frontend Full-Stack Journeys (Desktop & Mobile) | e2e | Complete user flows across all 4 tabs in `1440x900` desktop and `390x844` mobile viewports with zero console errors and zero horizontal overflow | `frontend/e2e/open-finance.spec.ts` | `cd frontend && npx playwright test e2e/open-finance.spec.ts --reporter=list` |

## Gate Check Commands

> Generated from codebase - confirm before Execute.

| Gate Level | When to Use | Command |
| --- | --- | --- |
| Quick | After backend or frontend tasks with unit tests only | `cd backend && ./mvnw test` (backend) or `cd frontend && npm run lint && npm test -- --watch=false` (frontend) |
| Full | After tasks with integration (`*IT.java`) or E2E Playwright tests | `cd backend && ./mvnw verify` (backend) or `cd frontend && npm run lint && npm test -- --watch=false && npx playwright test e2e/open-finance.spec.ts --reporter=list` (frontend) |
| Build | After phase completion or config/port-only tasks | `cd backend && ./mvnw test-compile && ./mvnw test && cd ../frontend && npm run lint && npm run build` |

---

## Execution Plan

Phases are ordered and run sequentially - each phase completes before the next begins, and tasks within a phase execute in order.

### Phase 1: Database Schema & Open Finance Domain Core

Schema PostgreSQL via Liquibase e núcleo de domínio 100% Java puro (`AD-003`).

```
T1 → T2 → T3 → T4 → T5 → T6
```

### Phase 2: Infrastructure — Security, Pluggy HTTP Client & Persistence

Configuração, criptografia AES-256-GCM, verificação HMAC de Webhooks, cliente Pluggy HTTP, persistência JPA e Read Model.

```
T6 → T7 → T8 → T9 → T10 → T11 → T12
```

### Phase 3: Application Use Cases — Connections, Sync Engine & Webhooks

Casos de uso de credenciais, vínculo de itens, cache de `apiKey`, motor de sincronização (`/v2/transactions` + `/bills`), processamento de Webhooks e consultas de contas/categorias.

```
T12 → T13 → T14 → T15 → T16 → T17
```

### Phase 4: Inbox Use Cases & REST API Layer

Casos de uso da Caixa de Entrada (importação, conciliação, descarte, lote) e exposição dos endpoints `/api/v1/open-finance/**` com testes de integração RestAssured.

```
T17 → T18 → T19 → T20 → T21
```

### Phase 5: Frontend — Foundation, Connections & Accounts/Cards UI

SDK `pluggy-connect-sdk`, serviços Angular/Signals, navegação `/open-finance`, abas `Conexões` e `Contas e Cartões` + detalhe de fatura de cartão.

```
T21 → T22 → T23 → T24 → T25 → T26 → T27
```

### Phase 6: Frontend — Inbox, Category Mappings & Full-Stack E2E

Aba `Caixa de Entrada`, modais de Importar e Conciliar, aba `Categorias Pluggy` e suíte Playwright E2E desktop + mobile.

```
T27 → T28 → T29 → T30 → T31 → T32
```

---

## Task Breakdown

### T1: Create Open Finance PostgreSQL schema migration

**What**: Criar a migration Liquibase `006-create-open-finance-schema.sql` com as 8 tabelas do contexto Open Finance (`pluggy_connections`, `bank_items`, `bank_accounts`, `credit_card_bills`, `bank_transactions`, `pluggy_categories`, `pluggy_category_mappings`, `pluggy_webhook_events`), FKs (`ON DELETE CASCADE`/`SET NULL`), índices únicos e parciais, registrando-a em `db.changelog-master.yaml`.
**Where**: `backend/src/main/resources/db/changelog/006-create-open-finance-schema.sql`
**Depends on**: None
**Reuses**: `backend/src/main/resources/db/changelog/001-create-schema.sql`
**Requirement**: OF-01, OF-08, OF-11

**Done when**:

- [x] Todas as 8 tabelas, constraints únicas (`uq_pluggy_connections_client_id`, `uq_bank_items_conn_ext`, `uq_bank_accounts_item_ext`, `uq_cc_bills_account_ext`, `uq_bank_tx_account_ext`, `uq_webhook_events_conn_event`) e índices parciais estão definidos em SQL formatado Liquibase
- [x] `linked_transaction_id` usa `ON DELETE SET NULL` e `lumo_category_id` usa `ON DELETE CASCADE`
- [x] `LiquibaseMigrationIT` atualizado verificando existência de todas as 8 tabelas e constraints no PostgreSQL 17
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT`
- [x] Test count: >= 2 integration assertions pass in `LiquibaseMigrationIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add open finance schema migration`

---

### T2: Create Pluggy category catalog and default mapping seed migration

**What**: Criar a migration Liquibase `007-seed-pluggy-category-mappings.sql` populando categorias PT-BR oficiais da Pluggy e mapeamentos padrão iniciais para as categorias seed do Lumo (`002-seed-catalog.sql` e `004-seed-reimbursement-category.sql`), registrando-a em `db.changelog-master.yaml`.
**Where**: `backend/src/main/resources/db/changelog/007-seed-pluggy-category-mappings.sql`
**Depends on**: T1
**Reuses**: `backend/src/main/resources/db/changelog/002-seed-catalog.sql`
**Requirement**: OF-24

**Done when**:

- [x] Categorias PT-BR padrão da Pluggy e mapeamentos iniciais (Alimentação, Moradia, Transporte, Saúde, Educação, Lazer, Salário, Cartão de Crédito, Reembolso/Rateio) são inseridos de forma idempotente (`ON CONFLICT DO NOTHING`)
- [x] `LiquibaseMigrationIT` confirma presença das linhas seed em `pluggy_categories` e `pluggy_category_mappings`
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT`
- [x] Test count: >= 3 integration assertions pass in `LiquibaseMigrationIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): seed pluggy categories and mappings`

---

### T3: Create Open Finance connection, item and account domain aggregates

**What**: Implementar os agregados puros Java `PluggyConnection`, `BankItem`, `BankAccount`, seus enums (`BankItemExecutionStatus`, `BankAccountType`, `BankAccountSubtype`) e as exceções de domínio (`OpenFinanceUnavailableException`, `PluggyGatewayException`, `InvalidWebhookSignatureException`) sem imports de frameworks (`AD-003`).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/openfinance/PluggyConnection.java`
**Depends on**: T2
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/stereotype/AggregateRoot.java`
**Requirement**: OF-01, OF-04, OF-08, OF-12

**Done when**:

- [x] Validações de `label` (1..80), `clientId` (UUID), `encryptedClientSecret` não vazio, cooldown de 5 min em `BankItem.canTriggerRemoteRefresh` e configuração de conta (`customName`, `defaultBeneficiaryId`, `syncToInbox`) implementadas
- [x] Testes unitários em `OpenFinanceConnectionDomainTest.java` cobrem todos os ramos válidos e inválidos
- [x] `CleanArchitectureArchTest` passa confirmando domínio 100% Java puro
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 12 unit tests pass in `OpenFinanceConnectionDomainTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add connection item and account domain`

---

### T4: Create CreditCardBill, BankTransaction and PluggyCategory domain aggregates

**What**: Implementar os agregados puros Java `CreditCardBill`, `BankTransaction`, `PluggyCategory`, `PluggyCategoryMapping` e seus enums (`InboxStatus`, `CreditCardBillStatus`, `BankTransactionDirection`, `BankTransactionStatus`, `InboxHeuristicHint`) com máquina de estados da Inbox, normalização de valor positivo, truncamento de descrição em 140 chars e promoção de fatura aberta para fechada.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/openfinance/BankTransaction.java`
**Depends on**: T3
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/transaction/TransactionType.java`
**Requirement**: OF-10, OF-11, OF-19, OF-22, OF-23

**Done when**:

- [x] Máquina de estados bloqueia reimportação/reconciliação com `ResourceConflictException` (`409`), rejeita `amount <= 0` na importação, suporta `ignore`/`restore`/`unlinkTransaction` e promove `OPEN:*` → `CLOSED` preservando `linkedTransactionId`
- [x] `BankTransaction.suggestedDescription()` aplica trim e trunca em 140 caracteres preservando o texto bruto completo
- [x] Testes unitários em `OpenFinanceLedgerDomainTest.java` cobrem todas as transições de estado e edge cases (`amount == 0`, >140 chars, `deletedAtProvider`)
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 16 unit tests pass in `OpenFinanceLedgerDomainTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add bill and bank transaction domain`

---

### T5: Create InboxHeuristicClassifier and ReconciliationCandidateScorer domain services

**What**: Implementar os serviços de domínio puros `InboxHeuristicClassifier` (detecção de possível pagamento de fatura e possível transferência interna entre contas conectadas) e `ReconciliationCandidateScorer` (ranqueamento determinístico de candidatos no `MonthlyBudget` por tipo, status aberto, valor e proximidade de data).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/openfinance/InboxHeuristicClassifier.java`
**Depends on**: T4
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/transaction/TransactionStatus.java`
**Requirement**: OF-19, OF-21

**Done when**:

- [x] `InboxHeuristicClassifier` identifica `POSSIBLE_BILL_PAYMENT` (palavras-chave, categoria Pluggy de pagamento de cartão ou casamento com fatura) e `POSSIBLE_INTERNAL_TRANSFER` (par de sinal oposto em outra conta `BANK` no mesmo valor em ±1 dia)
- [x] `ReconciliationCandidateScorer` ordena candidatos priorizando mesmo `type`, status `ESTIMATED`/`PENDING`, valor idêntico e menor distância em dias
- [x] Testes unitários em `InboxHeuristicsAndMatcherTest.java` cobrem todos os cenários e empates
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 10 unit tests pass in `InboxHeuristicsAndMatcherTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add inbox heuristics and matcher`

---

### T6: Define Open Finance domain repositories and application outbound ports

**What**: Definir as interfaces de repositório de domínio (`PluggyConnectionRepository`, `BankItemRepository`, `BankAccountRepository`, `CreditCardBillRepository`, `BankTransactionRepository`, `PluggyCategoryRepository`, `PluggyCategoryMappingRepository`, `PluggyWebhookEventRepository`) e os ports de aplicação (`PluggyClientPort`, `SecretCipherPort`, `WebhookSignatureVerifierPort`, `AsyncSyncDispatcherPort`, `OpenFinanceReadModelPort`, `OpenFinanceUnlinkPort`).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/PluggyClientPort.java`
**Depends on**: T5
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/auth/GoogleOAuthClientPort.java`
**Requirement**: OF-01, OF-08, OF-13, OF-23

**Done when**:

- [x] Todas as interfaces de repositório em `domain.openfinance` e ports em `application.openfinance` / `application.transaction` compilam sem dependências de infraestrutura
- [x] `CleanArchitectureArchTest` passa sem violações
- [x] Gate check passes: `cd backend && ./mvnw test-compile && ./mvnw test -Dtest=CleanArchitectureArchTest`
- [x] Test count: 4 ArchUnit rules pass in `CleanArchitectureArchTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): define repositories and outbound ports`

---

### T7: Add OpenFinanceConfig properties and optional compose environment variables

**What**: Criar `@ConfigMapping(prefix = "lumo.open-finance")` (`OpenFinanceConfig`) e declarar as propriedades padrão em `application.properties` (com chave determinística em `%dev`/`%test` e vazia opcional em `%prod`), adicionando `LUMO_OPEN_FINANCE_ENCRYPTION_KEY` e `LUMO_BACKEND_PUBLIC_URL` opcionais em `docker-compose.yml`, `docker-compose.prod.amd64.yml` e `docker-compose.prod.arm64.yml`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/openfinance/OpenFinanceConfig.java`
**Depends on**: T6
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthConfig.java`
**Requirement**: OF-01, OF-14

**Done when**:

- [x] `OpenFinanceConfig` expõe `baseUrl`, `encryptionKey`, `httpTimeoutSeconds` (15), `initialSyncDays` (90), `incrementalOverlapDays` (7), `remoteRefreshCooldownMinutes` (5), `maxTransactionPages` (20), `webhookToleranceSeconds` (300) e `publicBaseUrl`
- [x] Variáveis opcionais adicionadas aos compose files sem quebrar inicialização existente quando vazias
- [x] Teste unitário `OpenFinanceConfigTest.java` valida defaults e regras de timeout/limites
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 3 unit tests pass in `OpenFinanceConfigTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add open finance config and env vars`

---

### T8: Implement AES-256-GCM cipher, HMAC webhook verifier and error/auth filter wiring

**What**: Implementar `AesGcmSecretCipherAdapter` (`AES-256-GCM` com validação de ≥32 bytes e `OpenFinanceUnavailableException` 503 quando ausente), `HmacPluggyWebhookSignatureVerifier` (`HMAC-SHA256`, janela de 300s, comparação tempo-constante), além de atualizar `AuthRequestFilter` (liberando estritamente `POST /api/v1/open-finance/webhooks/pluggy/{uuid}`) e `ProblemDetailExceptionMapper` (`401`/`429`/`502`/`503`/`504`).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/openfinance/AesGcmSecretCipherAdapter.java`
**Depends on**: T7
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthRequestFilter.java`
**Requirement**: OF-01, OF-07, OF-13, OF-14

**Done when**:

- [x] `AesGcmSecretCipherAdapter` gera IV aleatório de 12 bytes por operação, usa prefixo `v1:` e lança `OpenFinanceUnavailableException` (`503`) se chave ausente/curta
- [x] `HmacPluggyWebhookSignatureVerifier` valida `<t>.<rawBody>`, rejeita desvio > 300s e usa `MessageDigest.isEqual`
- [x] `AuthRequestFilter` libera apenas `POST` em `/api/v1/open-finance/webhooks/pluggy/{uuid}` e continua bloqueando qualquer outra rota `/api/v1/open-finance/**` sem cookie
- [x] `ProblemDetailExceptionMapper` mapeia `503`, `401`, `429` (com header `Retry-After`), `502` e `504` em RFC 9457
- [x] Testes unitários em `OpenFinanceSecurityAdaptersTest.java` e `ProblemDetailExceptionMapperTest.java` passam
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 14 unit tests pass in `OpenFinanceSecurityAdaptersTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add cipher webhook verifier and filter`

---

### T9: Implement PluggyHttpClient adapter for Pluggy REST API

**What**: Implementar `PluggyHttpClient` (`PluggyClientPort`) usando `java.net.http.HttpClient` + Jackson cobrindo `POST /auth`, `POST /connect_token`, `GET /items/{id}`, `PATCH /items/{id}`, `GET /accounts?itemId=`, `GET /v2/transactions` (com `dateFrom` e cursor `after`), `GET /bills?accountId=`, `GET /bills/{billId}/transactions` e `GET /categories`, com timeout de 15s e zero log de segredos.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/openfinance/PluggyHttpClient.java`
**Depends on**: T8
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/auth/GoogleOAuthHttpClient.java`
**Requirement**: OF-01, OF-05, OF-08, OF-09, OF-10, OF-14, OF-24

**Done when**:

- [x] Todas as chamadas usam `X-API-KEY` (exceto `POST /auth`) e consomem estritamente `GET /v2/transactions` com extração do cursor `after` de `next`
- [x] Mapeia HTTP `401`/`403`, `429` (preservando `Retry-After`), `5xx` e timeouts (> 15s) para exceções de domínio sem nunca logar `clientSecret`, `apiKey` ou `connectToken`
- [x] Testes unitários em `PluggyHttpClientTest.java` (com `com.sun.net.httpserver.HttpServer` local) cobrem todos os endpoints, paginação `after` e falhas HTTP/timeout
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 12 unit tests pass in `PluggyHttpClientTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement PluggyHttpClient adapter`

---

### T10: Implement JPA entities and repository adapters for Open Finance persistence

**What**: Criar as entidades JPA e adaptadores de repositório Hibernate ORM para `PluggyConnection`, `BankItem`, `BankAccount`, `CreditCardBill`, `BankTransaction`, `PluggyCategory`, `PluggyCategoryMapping` e `PluggyWebhookEvent` no pacote `infrastructure.persistence.openfinance`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/openfinance/JpaPluggyConnectionRepository.java`
**Depends on**: T9
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/transaction/JpaTransactionRepository.java`
**Requirement**: OF-01, OF-11, OF-24

**Done when**:

- [x] Todos os 8 repositórios implementam integralmente os contratos de `domain.openfinance`, validando contra o schema Hibernate (`schema-management.strategy=validate`)
- [x] Testes de integração em `OpenFinancePersistenceIT.java` verificam persistência, upsert idempotente, deduplicação de eventos webhook e preservação de `transactions` ao deletar `pluggy_connections` ou `bank_items`
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=OpenFinancePersistenceIT`
- [x] Test count: >= 8 integration tests pass in `OpenFinancePersistenceIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add JPA entities and repositories`

---

### T11: Implement OpenFinanceReadModelAdapter for overview, cards, inbox and mappings

**What**: Implementar `OpenFinanceReadModelAdapter` (`OpenFinanceReadModelPort`) executando consultas otimizadas no PostgreSQL para saldo consolidado, contas/cartões ordenados, detalhe de fatura com busca case/accent-insensitive, listagem filtrada da Inbox (com contagem `pendingCount`, categoria sugerida ativa e beneficiário padrão) e listagem filtrada de mapeamentos Pluggy → Lumo.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/openfinance/OpenFinanceReadModelAdapter.java`
**Depends on**: T10
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/budget/BudgetReadModelAdapter.java`
**Requirement**: OF-16, OF-17, OF-19, OF-24

**Done when**:

- [x] Busca sem acentos e ordenação determinística (fatura `OPEN` primeiro seguida por fechadas desc; Inbox por data desc; contas por instituição e nome) executam no backend
- [x] Categorias inativas ou excluídas no Lumo são ignoradas silenciosamente na sugestão da Inbox
- [x] Testes de integração em `OpenFinanceReadModelIT.java` validam filtros, busca sem acentos, contagem `pendingCount` e saldo consolidado
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=OpenFinanceReadModelIT`
- [x] Test count: >= 8 integration tests pass in `OpenFinanceReadModelIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add OpenFinanceReadModelAdapter`

---

### T12: Wire OpenFinanceUnlinkPort into DeleteTransactionUseCase and add async sync dispatcher

**What**: Implementar `OpenFinanceUnlinkAdapter` (`OpenFinanceUnlinkPort`), injetá-lo em `DeleteTransactionUseCase` para retornar itens `IMPORTED`/`RECONCILED` a `PENDING_REVIEW` quando uma `Transaction` vinculada é excluída, e implementar `InMemoryAsyncSyncDispatcher` com pool de 2 daemon threads e coalescência por `(connectionId, externalItemId)`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/openfinance/InMemoryAsyncSyncDispatcher.java`
**Depends on**: T11
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/DeleteTransactionUseCase.java`
**Requirement**: OF-11, OF-13, OF-23

**Done when**:

- [x] Excluir uma `Transaction` vinculada a `bank_transactions` ou `credit_card_bills` limpa `linked_transaction_id` e restaura `inbox_status` para `PENDING_REVIEW` atomicamente
- [x] `InMemoryAsyncSyncDispatcher` coalesce múltiplos disparos concorrentes para o mesmo item em no máximo 1 reexecução sequencial subsequente
- [x] Testes unitários e de integração (`InMemoryAsyncSyncDispatcherTest.java` e `OpenFinancePersistenceIT`) confirmam coalescência e unlink atômico
- [x] Gate check passes: `cd backend && ./mvnw verify`
- [x] Test count: >= 5 tests pass across `InMemoryAsyncSyncDispatcherTest` and unlink IT

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add transaction unlink and async dispatcher`

---

### T13: Implement ManagePluggyConnectionUseCase and CreatePluggyConnectTokenUseCase

**What**: Implementar os casos de uso `@Command` `ManagePluggyConnectionUseCase` (criar validando via `POST /auth` e criptografando segredos, editar preservando segredos omitidos, excluir preservando `MonthlyBudget`) e `CreatePluggyConnectTokenUseCase` (emitir `connectToken` para novo vínculo ou `updateItem`).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/ManagePluggyConnectionUseCase.java`
**Depends on**: T12
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/stereotype/Command.java`
**Requirement**: OF-01, OF-02, OF-03, OF-05, OF-06

**Done when**:

- [x] Rejeita credenciais inválidas com `BusinessRuleViolationException` (`422`) sem persistir; preserva segredos ao editar campos em branco; nunca expõe `clientSecret` ou `webhookSecret` no retorno
- [x] Emite `connectToken` com ou sem `itemId` validando pertencimento do item à conexão
- [x] Testes unitários em `ManagePluggyConnectionUseCaseTest.java` cobrem todos os fluxos e erros (`422`, `404`, `409`, `503`)
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 10 unit tests pass in `ManagePluggyConnectionUseCaseTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add connection and connect token use cases`

---

### T14: Implement PluggyApiKeyCacheService and LinkBankItemUseCase

**What**: Implementar `PluggyApiKeyCacheService` (cache em memória por `connectionId` com renovação preventiva aos 105 min e retry transparente em `401`) e `LinkBankItemUseCase` (validar `itemId` via `GET /items/{id}`, deduplicar com `409 Conflict`, vincular item, disparar sync inicial e remover item preservando `MonthlyBudget`).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/LinkBankItemUseCase.java`
**Depends on**: T13
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/PluggyClientPort.java`
**Requirement**: OF-04, OF-06, OF-08

**Done when**:

- [x] `PluggyApiKeyCacheService` reutiliza `apiKey` dentro de 105 minutos, invalida e renova uma única vez em `401` e remove entrada ao atualizar/excluir conexão
- [x] `LinkBankItemUseCase` valida UUID de `itemId`, consulta exclusivamente `GET /items/{id}` (nunca `GET /items`), bloqueia duplicata com `409` e dispara sincronização inicial
- [x] Testes unitários em `PluggyApiKeyAndLinkItemTest.java` cobrem cache, renovação `401`, vínculo idempotente e exclusão
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 9 unit tests pass in `PluggyApiKeyAndLinkItemTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add apiKey cache and item linking`

---

### T15: Implement SyncBankItemUseCase with cursor pagination, bills and open bill updates

**What**: Implementar `SyncBankItemUseCase` com guarda de concorrência por item (`409` no manual), cooldown de 5 min em `PATCH /items/{id}`, sync de contas `BANK`/`CREDIT_CARD`, paginação por cursor `after` em `GET /v2/transactions` (90d inicial / 7d margem / teto 20 páginas), sync de `GET /bills` + `GET /bills/{id}/transactions` + fatura aberta `OPEN:*`, promoção `OPEN` → `CLOSED`, atualização automática de `Transaction` `ESTIMATED` (nunca tocando `SETTLED`), classificação heurística e isolamento de falhas parciais no sync global.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/SyncBankItemUseCase.java`
**Depends on**: T14
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/openfinance/InboxHeuristicClassifier.java`
**Requirement**: OF-08, OF-09, OF-10, OF-11, OF-12, OF-14, OF-22

**Done when**:

- [x] Pagina `GET /v2/transactions` via cursor `after` até `next == null` (ou teto de 20 páginas) com zero duplicatas ao reexecutar
- [x] Consolida fatura aberta `OPEN:*` e promove para `CLOSED` preservando `linkedTransactionId`; atualiza `amount`/status de `Transaction` `ESTIMATED` e nunca muta `Transaction` `SETTLED`
- [x] Isola falhas (`429`/`5xx`/timeout) por item no `syncAllActiveItems()` persistindo `lastErrorMessage`
- [x] Testes unitários em `SyncBankItemUseCaseTest.java` cobrem paginação multi-página, cooldown 5m, concorrência 409, fatura aberta→fechada, proteção de `SETTLED` e falha parcial
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 16 unit tests pass in `SyncBankItemUseCaseTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement SyncBankItemUseCase engine`

---

### T16: Implement ProcessPluggyWebhookUseCase for signed real-time events

**What**: Implementar `ProcessPluggyWebhookUseCase` validando `X-Pluggy-Signature` contra o `webhookSecret` descriptografado da conexão (rejeitando `401` se ausente/inválido/expirado ou se segredo não configurado), deduplicando `eventId`, tratando `item/error` e `transactions/deleted` (preservando `IMPORTED`/`RECONCILED`) e despachando sincronização assíncrona via `AsyncSyncDispatcherPort`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/ProcessPluggyWebhookUseCase.java`
**Depends on**: T15
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/WebhookSignatureVerifierPort.java`
**Requirement**: OF-13, OF-14

**Done when**:

- [x] Rejeita com `InvalidWebhookSignatureException` (`401`) quando `webhookSecret` não está configurado ou assinatura falha
- [x] Ignora `eventId` já processado idempotentemente; atualiza `executionStatus`/`lastErrorMessage` em `item/error`; marca `deletedAtProvider` preservando `MonthlyBudget` em `transactions/deleted`; despacha sync assíncrono nos demais eventos
- [x] Testes unitários em `ProcessPluggyWebhookUseCaseTest.java` cobrem todos os tipos de evento e rejeições de assinatura
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 10 unit tests pass in `ProcessPluggyWebhookUseCaseTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement ProcessPluggyWebhookUseCase`

---

### T17: Implement account config, category mapping and overview/card detail queries

**What**: Implementar `UpdateBankAccountConfigUseCase`, `SyncPluggyCategoriesUseCase`, `ManagePluggyCategoryMappingUseCase`, `GetOpenFinanceOverviewQuery` e `GetCreditCardDetailQuery`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/ManagePluggyCategoryMappingUseCase.java`
**Depends on**: T16
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/catalog/CatalogReferenceValidator.java`
**Requirement**: OF-16, OF-17, OF-24

**Done when**:

- [x] `UpdateBankAccountConfigUseCase` atualiza `customName`, `defaultBeneficiaryId` e `syncToInbox`, ajustando elegibilidade dos itens `PENDING_REVIEW`/`NOT_ELIGIBLE` da conta
- [x] `SyncPluggyCategoriesUseCase` atualiza `pluggy_categories` via `GET /categories` (PT-BR) e `ManagePluggyCategoryMappingUseCase` valida que a categoria Lumo está ativa antes de salvar o De/Para
- [x] Testes unitários em `AccountAndCategoryMappingUseCasesTest.java` cobrem todos os cenários válidos e de erro
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 10 unit tests pass in `AccountAndCategoryMappingUseCasesTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add account config and category use cases`

---

### T18: Implement Inbox queries and import, reconcile, ignore and batch use cases

**What**: Implementar `ListInboxItemsQuery`, `FindReconciliationCandidatesQuery`, `ImportInboxItemUseCase` (individual e lote, criando `MonthlyBudget` automaticamente via `CreateMonthlyBudgetUseCase` quando ausente), `ReconcileInboxItemUseCase` (atualizando valor/status/paymentDate da `Transaction` escolhida) e `IgnoreAndRestoreInboxItemUseCase` (individual e lote).
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/ImportInboxItemUseCase.java`
**Depends on**: T17
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/budget/CreateMonthlyBudgetUseCase.java`
**Requirement**: OF-19, OF-20, OF-21, OF-23

**Done when**:

- [x] Importar item para mês sem orçamento cria o `MonthlyBudget` (materializando recorrências) e cria `Transaction` vinculada atomicamente
- [x] Conciliar atualiza valor real e status alvo (`SETTLED`+`paymentDate` para `POSTED`/`PAID`, `PENDING` para `PENDING`/`CLOSED`, `ESTIMATED` para `OPEN`)
- [x] Lote (`batch-import` e `batch-ignore`) isola falhas individuais retornando contagem de sucessos e lista de erros; tentar reimportar/reconciliar item resolvido retorna `409 Conflict`
- [x] Testes unitários em `InboxWorkflowUseCasesTest.java` cobrem todos os fluxos, status de mapeamento e erros
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: >= 16 unit tests pass in `InboxWorkflowUseCasesTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement inbox import and reconcile use cases`

---

### T19: Implement PluggyConnectionResource, PluggyWebhookResource and integration tests

**What**: Implementar os endpoints REST de conexões, `connect-token`, vínculo/remoção/sync de itens e recebimento de Webhooks (`POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` com `byte[] rawBody`), criando `StubPluggyClient` (`@Alternative`/`@Priority` em `test`) e testes de integração `PluggyConnectionsAndWebhookIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/openfinance/PluggyConnectionResource.java`
**Depends on**: T18
**Reuses**: `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/auth/StubGoogleOAuthClient.java`
**Requirement**: OF-01, OF-02, OF-03, OF-04, OF-05, OF-06, OF-07, OF-12, OF-13, OF-14

**Done when**:

- [x] Todos os endpoints de conexões/itens exigem cookie `lumo_access` (`401` sem cookie) e nunca expõem `clientSecret` ou `webhookSecret`
- [x] `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` dispensa cookie, aceita assinatura HMAC válida (`200`) e rejeita assinatura ausente/adulterada/expirada (`401`)
- [x] `PluggyConnectionsAndWebhookIT` valida criação (`201`), credencial inválida (`422`), `connect-token`, `itemId` duplicado (`409`), sync manual + cooldown, webhook válido/inválido e exclusão preservando `MonthlyBudget`
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=PluggyConnectionsAndWebhookIT`
- [x] Test count: >= 10 integration tests pass in `PluggyConnectionsAndWebhookIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add connections and webhook REST API`

---

### T20: Implement BankAccountResource, PluggyCategoryMappingResource and integration tests

**What**: Implementar os endpoints REST `GET /overview`, `PATCH /accounts/{accountId}`, `GET /accounts/{accountId}/credit-card`, `GET /category-mappings`, `POST /categories/sync`, `PUT/DELETE /category-mappings/{pluggyCategoryId}` e seus testes de integração `BankAccountAndCategoryIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/openfinance/BankAccountResource.java`
**Depends on**: T19
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/catalog/CategoryResource.java`
**Requirement**: OF-16, OF-17, OF-24

**Done when**:

- [x] `GET /overview` retorna saldo consolidado, contas/cartões ordenados e `pendingInboxCount`; `GET /credit-card` retorna faturas (`OPEN` primeiro) e compras filtradas sem acentos
- [x] `PATCH /accounts/{accountId}` atualiza apelido, beneficiário padrão e `syncToInbox`; CRUD de mapeamentos reflete imediatamente nas sugestões da Inbox
- [x] `BankAccountAndCategoryIT` cobre todos os endpoints (happy path + `400`/`404`/`401`)
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=BankAccountAndCategoryIT`
- [x] Test count: >= 8 integration tests pass in `BankAccountAndCategoryIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add accounts cards and category REST API`

---

### T21: Implement OpenFinanceInboxResource and full backend integration tests

**What**: Implementar `OpenFinanceInboxResource` (`GET /inbox`, `GET /candidates`, `POST /import`, `POST /batch-import`, `POST /reconcile`, `PATCH /ignore`, `POST /batch-ignore`, `PATCH /restore`) e a suíte de integração `OpenFinanceInboxResourceIT.java` cobrindo todo o ciclo de vida com `MonthlyBudget` e `DeleteTransactionUseCase`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/openfinance/OpenFinanceInboxResource.java`
**Depends on**: T20
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/TransactionResource.java`
**Requirement**: OF-19, OF-20, OF-21, OF-22, OF-23

**Done when**:

- [x] `OpenFinanceInboxResourceIT` comprova: importação criando orçamento automático com recorrências, conciliação atualizando `ESTIMATED`→`SETTLED`, atualização automática de fatura aberta vinculada a `ESTIMATED` (sem alterar `SETTLED`), `409` ao reimportar, batch import/ignore, ignore/restore e retorno automático para `PENDING_REVIEW` ao excluir `Transaction` via `DELETE /api/v1/transactions/{id}`
- [x] Toda a suíte backend (`./mvnw verify` incluindo `CleanArchitectureArchTest`) passa verde
- [x] Gate check passes: `cd backend && ./mvnw verify`
- [x] Test count: >= 10 integration tests pass in `OpenFinanceInboxResourceIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(open-finance): add inbox REST API and IT suite`

---

### T22: Install pluggy-connect-sdk and create Angular models, API and widget services

**What**: Adicionar a dependência `pluggy-connect-sdk` em `frontend/package.json` e criar `open-finance.models.ts`, `OpenFinanceApiService` e `PluggyConnectWidgetService` (wrapper injetável sobre `PluggyConnect` que trata `onSuccess`, `onError`, `onClose` e suporta `updateItem`).
**Where**: `frontend/src/app/features/open-finance/open-finance-api.service.ts`
**Depends on**: T21
**Reuses**: `frontend/src/app/features/budgets/budgets-api.service.ts`
**Requirement**: OF-05, OF-15

**Done when**:

- [x] `pluggy-connect-sdk` instalado e tipado sem warnings de lint/build
- [x] `OpenFinanceApiService` mapeia todos os endpoints `/api/v1/open-finance/**`
- [x] `PluggyConnectWidgetService` encapsula `new PluggyConnect({ connectToken, updateItem, onSuccess, onError, onClose })` e é 100% testável sem rede externa
- [x] Testes unitários em `open-finance-api.service.spec.ts` e `pluggy-connect-widget.service.spec.ts` passam
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 8 unit tests pass

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add frontend API and Pluggy widget service`

---

### T23: Create OpenFinanceStoreService with Signals state management

**What**: Criar `OpenFinanceStoreService` gerenciando sinais reativos de conexões, status de criptografia, visão de contas/cartões, detalhe do cartão selecionado, itens da Inbox com filtros, contador `pendingInboxCount` e mapeamentos de categorias, integrando com `ToastService` e recarga de orçamentos.
**Where**: `frontend/src/app/features/open-finance/open-finance-store.service.ts`
**Depends on**: T22
**Reuses**: `frontend/src/app/features/budgets/budgets-store.service.ts`
**Requirement**: OF-15, OF-16, OF-19

**Done when**:

- [x] Signals expõem `loading`, `error`, `overview`, `inbox`, `pendingInboxCount`, `connections`, `encryptionConfigured`, `categoryMappings` e `selectedCardDetail`
- [x] Ações de mutação (sync, import, reconcile, ignore, restore, updateAccount, saveMapping) atualizam o estado de forma consistente e exibem toasts em português
- [x] Testes unitários em `open-finance-store.service.spec.ts` cobrem carregamentos, mutações e tratamento de erros RFC 9457
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 10 unit tests pass in `open-finance-store.service.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add OpenFinanceStoreService with signals`

---

### T24: Add Open Finance route, sidebar link and OpenFinancePageComponent shell

**What**: Registrar a rota lazy `/open-finance` em `app.routes.ts`, adicionar o link `Open Finance` na `AppShellComponent` (desktop + mobile) e criar `OpenFinancePageComponent` com abas (`Contas e Cartões`, `Caixa de Entrada` com badge `pendingInboxCount`, `Categorias Pluggy`, `Conexões`), botão global `Sincronizar tudo` e banner de aviso caso `encryptionConfigured == false`.
**Where**: `frontend/src/app/features/open-finance/open-finance-page.component.ts`
**Depends on**: T23
**Reuses**: `frontend/src/app/core/layout/app-shell.component.ts`
**Requirement**: OF-15, OF-18

**Done when**:

- [x] Link `Open Finance` aparece na sidebar desktop (expandida e recolhida com tooltip) e no drawer mobile
- [x] Abas alternam via query param `?tab=` preservando estado, exibindo badge de pendências quando `pendingInboxCount > 0`
- [x] Testes unitários em `open-finance-page.component.spec.ts` e `app-shell.component.spec.ts` passam
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 8 unit tests pass across shell and page specs

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): add Open Finance page shell and nav`

---

### T25: Implement OpenFinanceConnectionsTabComponent with manual itemId and Widget flows

**What**: Implementar a aba `Conexões` com formulário de cadastro/edição de credenciais Pluggy (campos write-only para segredos, beneficiário padrão), exibição da URL de Webhook com botão `Copiar URL`, lista de itens vinculados com badges de status e ações `Vincular Item por ID`, `Conectar via Pluggy Connect`, `Reautenticar`, `Sincronizar agora` e `Remover` com `<z-confirm-dialog>`.
**Where**: `frontend/src/app/features/open-finance/open-finance-connections-tab.component.ts`
**Depends on**: T24
**Reuses**: `frontend/src/app/shared/ui/alert-dialog/`
**Requirement**: OF-01, OF-02, OF-03, OF-04, OF-05, OF-06

**Done when**:

- [x] Formulário permite criar e editar credencial mantendo segredos preservados quando deixados em branco na edição
- [x] Botões `Conectar via Pluggy Connect` e `Reautenticar` solicitam `connectToken`, acionam `PluggyConnectWidgetService` e registram o item no `onSuccess` (sem criar item órfão no `onClose`/`onError`)
- [x] Exclusão de item ou conexão exige `<z-confirm-dialog>` explicando que os lançamentos no orçamento serão preservados
- [x] Testes unitários em `open-finance-connections-tab.component.spec.ts` cobrem CRUD, cópia de URL, widget success/close/error e confirmação de exclusão
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 9 unit tests pass in `open-finance-connections-tab.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement connections tab and widget UI`

---

### T26: Implement OpenFinanceAccountsTabComponent for balances, accounts and cards

**What**: Implementar a aba `Contas e Cartões` exibindo KPI de saldo consolidado, lista de contas `BANK` e cartões `CREDIT_CARD` ordenados, estado vazio com CTA para `Conexões`, estados de loading/erro com botão `Tentar novamente`, e modal de configuração de conta (apelido, `defaultBeneficiaryId`, toggle `syncToInbox`).
**Where**: `frontend/src/app/features/open-finance/open-finance-accounts-tab.component.ts`
**Depends on**: T25
**Reuses**: `frontend/src/app/shared/ui/dialog/`
**Requirement**: OF-16, OF-18

**Done when**:

- [x] Renderiza saldo total consolidado, dados completos de contas correntes/poupança e limites/datas de fechamento e vencimento dos cartões sem overflow em `390px` e `1280px`
- [x] Modal de edição persiste apelido, beneficiário padrão (`<z-select>`) e `syncToInbox`
- [x] Estados vazio, carregando e erro com retry funcionam conforme critério
- [x] Testes unitários em `open-finance-accounts-tab.component.spec.ts` passam
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 8 unit tests pass in `open-finance-accounts-tab.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement accounts and cards tab UI`

---

### T27: Implement CreditCardDetailDrawerComponent for itemized bill purchases

**What**: Implementar o painel/drawer `CreditCardDetailDrawerComponent` acionado ao selecionar um cartão de crédito, com seletor de faturas (`Aberta` primeiro e fechadas em ordem decrescente), resumo da fatura com link direto para o `MonthlyBudget` vinculado, campo de busca de compras (delegado ao endpoint backend sem acentos) com total filtrado visível e exibição de parcelas `N/M` em tabela desktop e cards mobile.
**Where**: `frontend/src/app/features/open-finance/credit-card-detail-drawer.component.ts`
**Depends on**: T26
**Reuses**: `frontend/src/app/shared/ui/select/`
**Requirement**: OF-17, OF-18

**Done when**:

- [x] Permite alternar entre fatura aberta e faturas fechadas exibindo status (`Aberta`/`Fechada`/`Paga`), total, vencimento e link ao orçamento quando vinculada
- [x] Busca aciona query no backend, atualiza compras exibidas e mostra total filtrado + badge `N/M` nas compras parceladas
- [x] Testes unitários em `credit-card-detail-drawer.component.spec.ts` cobrem troca de fatura, busca, total filtrado e estados vazio/erro
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 7 unit tests pass in `credit-card-detail-drawer.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement credit card bill detail drawer`

---

### T28: Implement OpenFinanceInboxTabComponent with filters, badges and batch actions

**What**: Implementar a aba `Caixa de Entrada` com filtros (status, conta/cartão, origem `Conta Bancária`/`Fatura de Cartão`, competência via `<z-month-picker>` e busca), badges contextuais (`Pendente no banco`, `Fatura Aberta`, `Possível pagamento de fatura / transferência interna`), seleção múltipla com ações em lote (`Importar selecionados`, `Ignorar selecionados`) e ações individuais (`Importar`, `Conciliar`, `Ignorar`, `Restaurar`).
**Where**: `frontend/src/app/features/open-finance/open-finance-inbox-tab.component.ts`
**Depends on**: T27
**Reuses**: `frontend/src/app/shared/ui/month-picker/`
**Requirement**: OF-19, OF-23

**Done when**:

- [x] Todos os filtros disparam consulta no backend e atualizam a listagem em tabela desktop (`1280px+`) e cards mobile (`390px`)
- [x] Exibe badges heurísticos e permite selecionar múltiplos itens `PENDING_REVIEW` para importar ou ignorar em lote, além de `Restaurar` em itens `IGNORED`
- [x] Testes unitários em `open-finance-inbox-tab.component.spec.ts` cobrem filtros, badges, seleção em lote e ações individuais
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 9 unit tests pass in `open-finance-inbox-tab.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement inbox tab with batch actions`

---

### T29: Implement InboxImportDialogComponent for creating budget transactions

**What**: Implementar `InboxImportDialogComponent` pré-preenchido com competência alvo, tipo (`EXPENSE`/`INCOME`), descrição (≤140 chars), valor, categoria sugerida via De/Para, `beneficiaryId` padrão, `originId` condicional para `INCOME`, `dueDate`/`paymentDate` via `<z-date-picker>` e status inicial mapeado, exibindo aviso explícito quando o `MonthlyBudget` do mês ainda não existir.
**Where**: `frontend/src/app/features/open-finance/inbox-import-dialog.component.ts`
**Depends on**: T28
**Reuses**: `frontend/src/app/shared/ui/date-picker/`
**Requirement**: OF-20

**Done when**:

- [x] Pré-preenche todos os campos conforme tipo (`BANK` vs `CREDIT_CARD` `OPEN`/`CLOSED`/`PAID`) e exibe banner informativo quando o orçamento do mês alvo será criado automaticamente
- [x] Campo `Origem` aparece apenas quando `type === 'INCOME'` (`AD-014`)
- [x] Testes unitários em `inbox-import-dialog.component.spec.ts` cobrem pré-preenchimento, aviso de criação de orçamento, validação e submissão
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 7 unit tests pass in `inbox-import-dialog.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement inbox import dialog`

---

### T30: Implement InboxReconcileDialogComponent for matching existing transactions

**What**: Implementar `InboxReconcileDialogComponent` carregando candidatos ranqueados do `MonthlyBudget` alvo (permitindo alternar mês ou visualizar todos os lançamentos do mês), destacando o melhor candidato sugerido e exibindo prévia das mudanças de valor/status/data de pagamento antes da confirmação.
**Where**: `frontend/src/app/features/open-finance/inbox-reconcile-dialog.component.ts`
**Depends on**: T29
**Reuses**: `frontend/src/app/shared/ui/dialog/`
**Requirement**: OF-21, OF-22

**Done when**:

- [x] Exibe lista ranqueada de candidatos do orçamento com destaque visual para recorrências/estimativas compatíveis e prévia clara do valor/status resultante
- [x] Submissão chama `reconcile` e fecha o diálogo atualizando Inbox e saldo do orçamento
- [x] Testes unitários em `inbox-reconcile-dialog.component.spec.ts` cobrem seleção, estado sem candidatos e confirmação
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 6 unit tests pass in `inbox-reconcile-dialog.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement inbox reconcile dialog`

---

### T31: Implement OpenFinanceCategoriesTabComponent for Pluggy category mappings

**What**: Implementar a aba `Categorias Pluggy` exibindo botão `Atualizar categorias Pluggy`, busca em tempo real (PT-BR, EN e categoria Lumo) e lista de categorias Pluggy com `<z-select>` para mapear/alterar ou limpar a `Category` ativa do Lumo.
**Where**: `frontend/src/app/features/open-finance/open-finance-categories-tab.component.ts`
**Depends on**: T30
**Reuses**: `frontend/src/app/shared/ui/select/`
**Requirement**: OF-24

**Done when**:

- [x] Permite buscar categorias Pluggy, sincronizar catálogo da Pluggy, vincular categoria Lumo via `PUT` e remover vínculo via `DELETE`
- [x] Testes unitários em `open-finance-categories-tab.component.spec.ts` cobrem busca, sync, atualização e remoção de mapeamento
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: >= 6 unit tests pass in `open-finance-categories-tab.component.spec.ts`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(open-finance): implement Pluggy category mappings tab`

---

### T32: Add full-stack Playwright E2E test suite for Open Finance (desktop & mobile)

**What**: Criar a suíte Playwright `frontend/e2e/open-finance.spec.ts` validando de ponta a ponta (em `1440x900` desktop e `390x844` mobile) o fluxo completo: cadastro de conexão Pluggy, cópia de URL de webhook, vínculo de item + sync, visualização de saldos e detalhe de fatura de cartão com busca, mapeamento de categoria, revisão na Inbox (importar criando orçamento, conciliar com recorrência, ignorar pagamento de fatura, restaurar), zero erros no console e zero overflow horizontal.
**Where**: `frontend/e2e/open-finance.spec.ts`
**Depends on**: T31
**Reuses**: `frontend/e2e/lumo-mvp.spec.ts`
**Requirement**: OF-01, OF-02, OF-03, OF-04, OF-05, OF-06, OF-15, OF-16, OF-17, OF-18, OF-19, OF-20, OF-21, OF-22, OF-23, OF-24

**Done when**:

- [x] Cenários desktop (`1440x900`) e mobile (`390x844`) exercitam todas as 4 abas e verificam `document.documentElement.scrollWidth <= window.innerWidth` e zero `console.error`
- [x] Verifica criação automática de `MonthlyBudget`, conciliação com lançamento existente e atualização da fatura consolidada
- [x] Gate check passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false && npx playwright test e2e/open-finance.spec.ts --reporter=list`
- [x] Test count: >= 4 E2E tests pass across desktop and mobile projects

**Tests**: e2e
**Gate**: full
**Commit**: `test(open-finance): add desktop and mobile Playwright E2E`

---

## Checks

**C1** - Cadastro de credencial Pluggy valida `/auth`, criptografa `clientSecret`/`webhookSecret` em `AES-256-GCM` e retorna `201` sem expor segredos (OF-01, AC 1)
Proof: run backend-it | PluggyConnectionsAndWebhookIT

**C2** - Credenciais rejeitadas pela Pluggy (`401`/`403`) retornam `422` RFC 9457 sem persistir no banco (OF-01, AC 2)
Proof: run backend-it | PluggyConnectionsAndWebhookIT

**C3** - Edição de conexão com segredos em branco preserva valores criptografados anteriores (OF-02, AC 3)
Proof: run backend-unit | ManagePluggyConnectionUseCaseTest

**C4** - Aba Conexões exibe URL de Webhook pronta e botão de cópia + status do segredo (OF-03, AC 4)
Proof: run frontend-unit | OpenFinanceConnectionsTabComponent

**C5** - Vínculo manual de `itemId` consulta `GET /items/{id}`, bloqueia duplicata com `409` e dispara sync inicial (OF-04, AC 5)
Proof: run backend-it | PluggyConnectionsAndWebhookIT

**C6** - Geração de `connectToken` e integração com `pluggy-connect-sdk` suportam conectar novo item e reautenticar `updateItem` sem criar item órfão no fechamento (OF-05, AC 6)
Proof: run frontend-unit | PluggyConnectWidgetService

**C7** - Exclusão de conexão ou item remove espelho Open Finance preservando 100% das `Transaction` no `MonthlyBudget` (OF-06, AC 8)
Proof: run backend-it | OpenFinancePersistenceIT

**C8** - Endpoints `/api/v1/open-finance/**` exigem cookie `lumo_access` (`401` sem cookie) enquanto o endpoint de Webhook é autenticado via HMAC (OF-07, AC 9)
Proof: run backend-it | PluggyConnectionsAndWebhookIT

**C9** - Cache de `apiKey` renova preventivamente antes de 2h e faz retry único em `401` (OF-08, AC 1)
Proof: run backend-unit | PluggyApiKeyAndLinkItemTest

**C10** - Sincronização de transações bancárias usa exclusivamente `GET /v2/transactions` com `dateFrom` e cursor `after`, normalizando valores positivos e tipo `EXPENSE`/`INCOME` (OF-09, AC 2)
Proof: run backend-unit | PluggyHttpClientTest

**C11** - Sincronização de cartão consome `GET /bills`, `GET /bills/{id}/transactions` e consolida a fatura aberta atual (OF-10, AC 3)
Proof: run backend-unit | SyncBankItemUseCaseTest

**C12** - Reexecução de sincronização e eventos duplicados garantem zero duplicatas e bloqueiam sync manual concorrente com `409` (OF-11, AC 4)
Proof: run backend-unit | SyncBankItemUseCaseTest

**C13** - Sync manual respeita cooldown mínimo de 5 minutos para `PATCH /items/{id}` e retorna contagens de resumo (OF-12, AC 5)
Proof: run backend-unit | SyncBankItemUseCaseTest

**C14** - Webhook valida `X-Pluggy-Signature` HMAC-SHA256 sobre raw body com tolerância de 5 minutos, rejeitando inválido/ausente/sem segredo com `401` e aceitando válido com `200` (OF-13, AC 7)
Proof: run backend-it | PluggyConnectionsAndWebhookIT

**C15** - Falhas `429`/`5xx`/timeout e eventos `item/error` são isolados por item sem perder dados em cache; ausência de chave de criptografia em `%prod` retorna `503` (OF-14, AC 11)
Proof: run backend-unit | OpenFinanceSecurityAdaptersTest

**C16** - Menu lateral e rota `/open-finance` exibem as 4 abas com badge `pendingInboxCount` e funcionam sem overflow em `1440px` e `390px` (OF-15, AC 1)
Proof: run frontend-e2e | open-finance.spec.ts

**C17** - Aba Contas e Cartões exibe saldo consolidado e permite editar apelido, beneficiário padrão e `syncToInbox` refletindo na Inbox (OF-16, AC 2)
Proof: run backend-it | BankAccountAndCategoryIT

**C18** - Detalhe do cartão exibe faturas (`OPEN` primeiro, fechadas desc), compras com parcelas `N/M` e filtro de busca sem acentos (OF-17, AC 4)
Proof: run backend-it | BankAccountAndCategoryIT

**C19** - Estados vazio, loading e erro com retry renderizam corretamente nas telas de Open Finance (OF-18, AC 6)
Proof: run frontend-unit | OpenFinanceAccountsTabComponent

**C20** - Inbox lista transações `BANK` (>0) e faturas consolidadas `CREDIT_CARD` (>0) com filtros e badges heurísticos de pagamento de fatura / transferência interna (OF-19, AC 1)
Proof: run backend-it | OpenFinanceReadModelIT

**C21** - Importação da Inbox cria `MonthlyBudget` (com recorrências) quando ausente e grava `Transaction` vinculada atomicamente (OF-20, AC 4)
Proof: run backend-it | OpenFinanceInboxResourceIT

**C22** - Conciliação na Inbox atualiza `Transaction` existente com valor real, status alvo e `paymentDate` (OF-21, AC 5)
Proof: run backend-it | OpenFinanceInboxResourceIT

**C23** - Nova sincronização atualiza valor/fechamento de fatura aberta vinculada a `Transaction` `ESTIMATED` sem nunca sobrescrever `SETTLED` (OF-22, AC 6)
Proof: run backend-it | OpenFinanceInboxResourceIT

**C24** - Ações em lote, `Ignorar`/`Restaurar`, bloqueio `409` de reimportação e retorno automático para `PENDING_REVIEW` ao excluir `Transaction` funcionam integralmente (OF-23, AC 9)
Proof: run backend-it | OpenFinanceInboxResourceIT

**C25** - Mapeamento Categoria Pluggy → Categoria Lumo (com seed PT-BR, sync `/categories`, busca e CRUD) pré-preenche sugestões da Inbox sem alterar lançamentos já importados (OF-24, AC 2)
Proof: run backend-it | BankAccountAndCategoryIT

---

## Handoff

The feature's live state, written as it happens - a compaction gives no warning.

**Settled mid-build:** none
**Dispatched:** none
**Walked:** none

---

## Phase Execution Map

```
Phase 1 → Phase 2 → Phase 3 → Phase 4 → Phase 5 → Phase 6

Phase 1:  T1 → T2 → T3 → T4 → T5 → T6
Phase 2:  T6 → T7 → T8 → T9 → T10 → T11 → T12
Phase 3:  T12 → T13 → T14 → T15 → T16 → T17
Phase 4:  T17 → T18 → T19 → T20 → T21
Phase 5:  T21 → T22 → T23 → T24 → T25 → T26 → T27
Phase 6:  T27 → T28 → T29 → T30 → T31 → T32
```

---

## Task Granularity Check

| Task | Scope | Status |
| --- | --- | --- |
| T1..T2 | 1 migration SQL cada | ✅ Granular |
| T3..T6 | 1 camada/grupo coeso de domínio/ports cada | ✅ Granular |
| T7..T12 | 1 adapter/componente de infraestrutura cada | ✅ Granular |
| T13..T18 | 1 caso de uso coeso (ou par acoplado) cada | ✅ Granular |
| T19..T21 | 1 REST resource + suíte IT co-localizada cada | ✅ Granular |
| T22..T31 | 1 serviço/store/componente Angular cada | ✅ Granular |
| T32 | 1 suíte Playwright E2E completa desktop+mobile | ✅ Granular |

---

## Diagram-Definition Cross-Check

| Task | Depends On (task body) | Diagram Shows | Status |
| --- | --- | --- | --- |
| T1 | None | Phase 1 root | ✅ Match |
| T2 | T1 | T1 → T2 | ✅ Match |
| T3 | T2 | T2 → T3 | ✅ Match |
| T4 | T3 | T3 → T4 | ✅ Match |
| T5 | T4 | T4 → T5 | ✅ Match |
| T6 | T5 | T5 → T6 | ✅ Match |
| T7 | T6 | T6 → T7 | ✅ Match |
| T8 | T7 | T7 → T8 | ✅ Match |
| T9 | T8 | T8 → T9 | ✅ Match |
| T10 | T9 | T9 → T10 | ✅ Match |
| T11 | T10 | T10 → T11 | ✅ Match |
| T12 | T11 | T11 → T12 | ✅ Match |
| T13 | T12 | T12 → T13 | ✅ Match |
| T14 | T13 | T13 → T14 | ✅ Match |
| T15 | T14 | T14 → T15 | ✅ Match |
| T16 | T15 | T15 → T16 | ✅ Match |
| T17 | T16 | T16 → T17 | ✅ Match |
| T18 | T17 | T17 → T18 | ✅ Match |
| T19 | T18 | T18 → T19 | ✅ Match |
| T20 | T19 | T19 → T20 | ✅ Match |
| T21 | T20 | T20 → T21 | ✅ Match |
| T22 | T21 | T21 → T22 | ✅ Match |
| T23 | T22 | T22 → T23 | ✅ Match |
| T24 | T23 | T23 → T24 | ✅ Match |
| T25 | T24 | T24 → T25 | ✅ Match |
| T26 | T25 | T25 → T26 | ✅ Match |
| T27 | T26 | T26 → T27 | ✅ Match |
| T28 | T27 | T27 → T28 | ✅ Match |
| T29 | T28 | T28 → T29 | ✅ Match |
| T30 | T29 | T29 → T30 | ✅ Match |
| T31 | T30 | T30 → T31 | ✅ Match |
| T32 | T31 | T31 → T32 | ✅ Match |

---

## Test Co-location Validation

| Task | Code Layer Created/Modified | Matrix Requires | Task Says | Status |
| --- | --- | --- | --- | --- |
| T1, T2 | Liquibase SQL Migrations | integration | integration | ✅ OK |
| T3, T4, T5 | Backend Domain | unit | unit | ✅ OK |
| T6, T7 | Backend Ports & Config | unit | unit | ✅ OK |
| T8, T9 | Backend Infra Adapters | unit | unit | ✅ OK |
| T10, T11, T12 | Backend Persistence & Unlink/Dispatcher | integration | integration | ✅ OK |
| T13..T18 | Backend Application Use Cases | unit | unit | ✅ OK |
| T19..T21 | Backend REST Resources | integration | integration | ✅ OK |
| T22..T31 | Frontend Services / Store / Components | unit | unit | ✅ OK |
| T32 | Frontend Full-Stack Journeys | e2e | e2e | ✅ OK |
