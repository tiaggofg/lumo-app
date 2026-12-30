# Mobile UX, Transactions Ordering & Loading Skeletons Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, the walk, check_proofs, the Verifier and the screens sub-agent).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

---

**Spec**: `.specs/features/13-mobile-ux-transactions-skeletons/spec.md`
**Design**: `.specs/features/13-mobile-ux-transactions-skeletons/design.md`
**Status**: Completed
**Build**: `cd backend && ./mvnw test-compile; cd frontend && npm run lint && npm run build`
**Run backend-unit**: `cd backend && ./mvnw test -Dtest=ListBudgetTransactionsUseCaseTest,CleanArchitectureArchTest`
**Run backend-it**: `cd backend && ./mvnw verify -DskipUTs -Dit.test=TransactionResourceIT,RecurringTransactionResourceIT,AuthProtectionIT`
**Run frontend-unit**: `cd frontend && npm test -- --watch=false`

---

## Test Coverage Matrix

> Generated from codebase, project guidelines, and spec - confirm before Execute. Guidelines found: `AGENTS.md`, `backend/pom.xml`, `frontend/package.json`, `frontend/angular.json`, `frontend/playwright.config.ts`, `.agents/rules/post-implementation-testing.md`.

| Code Layer | Required Test Type | Coverage Expectation | Location Pattern | Run Command |
| --- | --- | --- | --- | --- |
| Backend Query Port / DTO (`TransactionQueryPort`) | none | Definido como `record` de saída; validado por compilação e pelos testes de use case e integração | `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/TransactionQueryPort.java` | build gate only |
| Backend Persistence Query Adapter (`TransactionQueryAdapter`) | integration | Ordenação `amount DESC, due_date ASC NULLS LAST, created_at ASC` e aplicação de todos os filtros SQL | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/TransactionResourceIT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=TransactionResourceIT` |
| Backend Application Use Case (`ListBudgetTransactionsUseCase`) | unit | Particionamento `incomes` vs `expenses`, preservação de ordem, listas vazias para filtros exclusivos, `ResourceNotFoundException` (`404`) e isolamento `AD-003` | `backend/src/test/java/io/github/tiaggofg/lumo/application/transaction/*Test.java` | `cd backend && ./mvnw test -Dtest=ListBudgetTransactionsUseCaseTest,CleanArchitectureArchTest` |
| Backend REST Resource (`BudgetTransactionResource`) | integration | Contrato JSON `{ incomes, expenses }`, filtros (`type`, `status`, `categoryId`, `beneficiaryId`, `originId`, `search`), erros `404` e `401` RFC 9457 e regressão de recorrências | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/web/**/*IT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=TransactionResourceIT,RecurringTransactionResourceIT,AuthProtectionIT` |
| Frontend Models & Barrel Exports (`api.models.ts`, `shared/ui/index.ts`) | none | Tipos e reexports validados por `ng build` e `npm run lint` | `frontend/src/app/core/models/api.models.ts`, `frontend/src/app/shared/ui/index.ts` | build gate only |
| Frontend Store & Services (`BudgetsStoreService`) | unit | Consumo de `{ incomes, expenses }`, `transactions` computado contínuo, `loadingTransactions`, limpeza em erro e descarte de respostas fora de ordem | `frontend/src/app/features/budgets/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Frontend Shared UI & Page Components | unit | `<z-skeleton>`, `<app-boot-skeleton>` (`shell`/`login`, timer `2000ms` e cleanup), `App`, KPI mobile consolidado, filtros recolhíveis com contador e skeletons em `/dashboard`, `/budgets`, `/budgets/:id`, `/recurrences`, `/catalog` | `frontend/src/app/**/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Frontend Full-Stack E2E (Desktop & Mobile) | e2e | Lista contínua Receitas → Despesas (`amount DESC`), altura KPI mobile `<= 210px` em `390x844`, filtros recolhíveis, boot skeleton Neon com aviso após `2000ms` e skeletons nas rotas sem flash de vazio ou erro de console | `frontend/e2e/*.spec.ts` | `cd frontend && npx playwright test --reporter=list` |
| Documentation (`docs/api-rest.md`) | none | Revisão do contrato `{ incomes, expenses }` e ordenação `amount DESC` (build gate only) | `docs/api-rest.md` | build gate only |

## Gate Check Commands

> Generated from codebase - confirm before Execute.

| Gate Level | When to Use | Command |
| --- | --- | --- |
| Quick | After tasks with unit tests only | `cd backend && ./mvnw test` (backend) / `cd frontend && npm run lint && npm test -- --watch=false` (frontend) |
| Full | After tasks with e2e/integration tests | `cd backend && ./mvnw verify` (backend IT) / `cd frontend && npm run lint && npm run build && npm test -- --watch=false && npx playwright test --reporter=list` (frontend E2E) |
| Build | After config/model/barrel/docs-only tasks or phase completion | `cd backend && ./mvnw test-compile && cd ../frontend && npm run lint && npm run build` |

---

## Execution Plan

Phases are ordered and run sequentially - each phase completes before the next begins, and tasks within a phase execute in order.

### Phase 1: Backend Grouped Transactions & Amount DESC Ordering

Evolui o contrato de `GET /api/v1/budgets/{budgetId}/transactions` para `{ "incomes": [...], "expenses": [...] }` ordenado por `amount DESC, due_date ASC NULLS LAST, created_at ASC`, preservando compilação intermediária e cobertura de testes unitários, ArchUnit e integração.

```
T1 → T2 → T3 → T4 → T5
```

### Phase 2: Frontend Shared Skeleton Primitive & Neon Cold-Start Boot

Cria o componente reutilizável ZardUI `<z-skeleton>`, o `<app-boot-skeleton>` com aviso após `2000ms` e conecta ao estado `AuthService.status() === 'loading'` em `App`.

```
T6 → T7 → T8 → T9
```

### Phase 3: Budget Store Grouped Contract & Budget Detail Mobile UX

Atualiza o modelo/store de orçamentos para o payload agrupado com guarda contra respostas fora de ordem e implementa KPI consolidado mobile, filtros recolhíveis com contador, lista única contínua e skeletons em `/budgets/:id`.

```
T10 → T11 → T12
```

### Phase 4: Remaining Page Skeletons, E2E Verification & Docs Sync

Adiciona skeletons estruturais em `/dashboard`, `/budgets`, `/recurrences` e `/catalog`, atualiza a suíte E2E desktop/mobile e sincroniza `docs/api-rest.md`.

```
T13 → T14 → T15 → T16 → T17 → T18
```

---

## Task Breakdown

### T1: Define `GroupedTransactionsOutput` record in `TransactionQueryPort`

**What**: Adicionar o record `GroupedTransactionsOutput(List<TransactionOutput> incomes, List<TransactionOutput> expenses)` em `TransactionQueryPort`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/TransactionQueryPort.java`
**Depends on**: None
**Reuses**: Record `TransactionOutput` existente em `TransactionQueryPort.java`
**Requirement**: UXM-01, UXM-02, UXM-04

**Done when**:

- [x] `GroupedTransactionsOutput` está definido em `TransactionQueryPort` com os campos `incomes` e `expenses` (`List<TransactionOutput>`).
- [x] Nenhum import de framework ou infraestrutura foi adicionado à camada `domain`.
- [x] Gate check passes: `cd backend && ./mvnw test-compile`

**Tests**: none
**Gate**: build
**Commit**: `feat(backend): add GroupedTransactionsOutput query record`

---

### T2: Update SQL ordering in `TransactionQueryAdapter` to `amount DESC` with deterministic tie-breaker

**What**: Alterar a ordenação SQL de `findByBudgetWithFilters` em `TransactionQueryAdapter` para `ORDER BY t.amount DESC, t.due_date ASC NULLS LAST, t.created_at ASC` e atualizar asserções de ordenação em `TransactionResourceIT`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/transaction/TransactionQueryAdapter.java`
**Depends on**: T1
**Reuses**: Query nativa e filtros dinâmicos existentes em `TransactionQueryAdapter.java`
**Requirement**: UXM-01, UXM-02

**Done when**:

- [x] `findByBudgetWithFilters` ordena por `t.amount DESC, t.due_date ASC NULLS LAST, t.created_at ASC`.
- [x] `TransactionResourceIT` valida a ordenação por valor decrescente com desempate por `dueDate ASC NULLS LAST`.
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=TransactionResourceIT`
- [x] Test count: todos os métodos de `TransactionResourceIT` passam sem exclusões.

**Tests**: integration
**Gate**: full
**Commit**: `feat(backend): order transactions by amount DESC in SQL`

---

### T3: Add `executeGrouped` partitioning incomes and expenses in `ListBudgetTransactionsUseCase`

**What**: Adicionar `executeGrouped(...)` em `ListBudgetTransactionsUseCase` mantendo `execute(...)` temporariamente para compilação até T4, com testes unitários em `ListBudgetTransactionsUseCaseTest`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/ListBudgetTransactionsUseCase.java`
**Depends on**: T2
**Reuses**: Validação `budgetRepository.findById(budgetId)` e `TransactionQueryPort` existentes
**Requirement**: UXM-01, UXM-02, UXM-04

**Done when**:

- [x] `executeGrouped(...)` lança `ResourceNotFoundException` quando o orçamento não existe.
- [x] `executeGrouped(...)` particiona `INCOME` em `incomes` e `EXPENSE` em `expenses` preservando a ordem recebida de `TransactionQueryPort`.
- [x] `ListBudgetTransactionsUseCaseTest` cobre particionamento, listas vazias para filtros exclusivos (`type=INCOME`, `type=EXPENSE`) e exceção `404`.
- [x] Gate check passes: `cd backend && ./mvnw test -Dtest=ListBudgetTransactionsUseCaseTest,CleanArchitectureArchTest`
- [x] Test count: todos os testes de `ListBudgetTransactionsUseCaseTest` e `CleanArchitectureArchTest` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(backend): add executeGrouped to ListBudgetTransactionsUseCase`

---

### T4: Return `GroupedTransactionsOutput` from `BudgetTransactionResource` and update IT suites

**What**: Alterar `BudgetTransactionResource.listByBudget` para chamar `executeGrouped(...)` retornando `GroupedTransactionsOutput`, e atualizar `TransactionResourceIT` e `RecurringTransactionResourceIT` para o payload `{ "incomes": [...], "expenses": [...] }`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/BudgetTransactionResource.java`
**Depends on**: T3
**Reuses**: `ListBudgetTransactionsUseCase.executeGrouped` e `AuthProtectionIT` existentes
**Requirement**: UXM-01, UXM-02, UXM-04

**Done when**:

- [x] `GET /api/v1/budgets/{budgetId}/transactions` retorna HTTP `200` com JSON `{ "incomes": [...], "expenses": [...] }` ordenado por `amount DESC, due_date ASC NULLS LAST, created_at ASC`.
- [x] `TransactionResourceIT` valida filtros (`type=INCOME` → `expenses: []`, `type=EXPENSE` → `incomes: []`, `originId`, `search`) e erro `404` RFC 9457.
- [x] `RecurringTransactionResourceIT` valida a materialização lendo `expenses`/`incomes` do novo payload agrupado.
- [x] `AuthProtectionIT` confirma que o endpoint sem sessão retorna `401` `application/problem+json`.
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=TransactionResourceIT,RecurringTransactionResourceIT,AuthProtectionIT`
- [x] Test count: todas as três classes IT passam sem exclusões.

**Tests**: integration
**Gate**: full
**Commit**: `feat(backend): return grouped incomes and expenses on GET transactions`

---

### T5: Remove deprecated flat `execute` method from `ListBudgetTransactionsUseCase`

**What**: Remover o método legado plano `execute(...)` de `ListBudgetTransactionsUseCase` após migração completa em T4 e confirmar `ListBudgetTransactionsUseCaseTest` + `CleanArchitectureArchTest`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/ListBudgetTransactionsUseCase.java`
**Depends on**: T4
**Reuses**: `ListBudgetTransactionsUseCaseTest` e `CleanArchitectureArchTest`
**Requirement**: UXM-04

**Done when**:

- [x] Apenas `executeGrouped(...)` permanece em `ListBudgetTransactionsUseCase`.
- [x] `CleanArchitectureArchTest` confirma isolamento total da camada `domain` (`AD-003`).
- [x] Gate check passes: `cd backend && ./mvnw test -Dtest=ListBudgetTransactionsUseCaseTest,CleanArchitectureArchTest`
- [x] Test count: todos os testes unitários do use case e ArchUnit passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `refactor(backend): remove legacy flat transaction list method`

---

### T6: Create reusable ZardUI `<z-skeleton>` component with unit tests

**What**: Criar `ZSkeletonComponent` (`<z-skeleton>`) com suporte a `shape` (`rect` | `circle` | `pill`), `styleClass`, Light/Dark Mode, `aria-hidden="true"` e `motion-reduce:animate-none`, junto com `z-skeleton.component.spec.ts`.
**Where**: `frontend/src/app/shared/ui/skeleton/z-skeleton.component.ts`
**Depends on**: None
**Reuses**: Convenções standalone + Signals de `frontend/src/app/shared/ui/`
**Requirement**: UXM-10

**Done when**:

- [x] `<z-skeleton>` renderiza classes de superfície para Light e Dark Mode, `animate-pulse`, `motion-reduce:animate-none` e `aria-hidden="true"`.
- [x] `z-skeleton.component.spec.ts` cobre variantes `rect`, `circle`, `pill`, `styleClass`, `aria-hidden="true"` e `motion-reduce:animate-none`.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: novos testes de `ZSkeletonComponent` e suíte existente passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(ui): add reusable z-skeleton ZardUI primitive`

---

### T7: Export `ZSkeletonComponent` from ZardUI barrel

**What**: Exportar `ZSkeletonComponent` em `frontend/src/app/shared/ui/index.ts`.
**Where**: `frontend/src/app/shared/ui/index.ts`
**Depends on**: T6
**Reuses**: Padrão de exportação de `frontend/src/app/shared/ui/index.ts`
**Requirement**: UXM-10

**Done when**:

- [x] `ZSkeletonComponent` é exportado por `frontend/src/app/shared/ui/index.ts`.
- [x] Gate check passes: `cd frontend && npm run lint && npm run build`

**Tests**: none
**Gate**: build
**Commit**: `feat(ui): export ZSkeletonComponent from shared UI barrel`

---

### T8: Create `AppBootSkeletonComponent` with shell/login modes and 2s notice

**What**: Criar `AppBootSkeletonComponent` exibindo skeleton de App Shell (topbar dark mobile + sidebar dark desktop respeitando `SIDEBAR_COLLAPSED_STORAGE_KEY`) ou card de login (`mode="login"`), exibindo `"Conectando ao servidor..."` (`role="status"`, `aria-live="polite"`) após `slowThresholdMs` (`2000ms`) e limpando o timer no destroy, com `app-boot-skeleton.component.spec.ts`.
**Where**: `frontend/src/app/core/layout/app-boot-skeleton.component.ts`
**Depends on**: T7
**Reuses**: `ZSkeletonComponent` e `SIDEBAR_COLLAPSED_STORAGE_KEY` de `app-shell.component.ts`
**Requirement**: UXM-11, UXM-12, UXM-16

**Done when**:

- [x] Modo `shell` renderiza `data-testid="boot-shell-skeleton"` com `aria-busy="true"` e respeita estado colapsado da sidebar via `try/catch` em `localStorage`.
- [x] Modo `login` renderiza `data-testid="boot-login-skeleton"` sem sidebar autenticada.
- [x] Após `2000ms`, renderiza `data-testid="boot-slow-notice"` com `"Conectando ao servidor..."`, `role="status"` e `aria-live="polite"`; timer é cancelado em `ngOnDestroy`/`DestroyRef`.
- [x] `app-boot-skeleton.component.spec.ts` testa ambos os modos, disparo após `2000ms` com fake timers e cancelamento antes do limite.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: novos testes de `AppBootSkeletonComponent` e suíte existente passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(frontend): add cold-start AppBootSkeletonComponent`

---

### T9: Render `<app-boot-skeleton>` in `App` while `AuthService.status()` is `'loading'`

**What**: Atualizar `App` para injetar `AuthService` e `DOCUMENT`, renderizando `<app-boot-skeleton [mode]="isLoginBoot() ? 'login' : 'shell'" />` enquanto `authService.status() === 'loading'`, junto com `app.spec.ts`.
**Where**: `frontend/src/app/app.ts`
**Depends on**: T8
**Reuses**: `AuthService.status()` e `AppBootSkeletonComponent`
**Requirement**: UXM-11, UXM-12, UXM-16

**Done when**:

- [x] Enquanto `authService.status() === 'loading'`, `<app-boot-skeleton>` é exibido (`login` quando pathname é `/login`, `shell` nas demais rotas).
- [x] Quando `authService.status()` transita para `'authenticated'` ou `'unauthenticated'`, `<app-boot-skeleton>` é removido imediatamente.
- [x] `app.spec.ts` cobre estado `loading` em rota privada e em `/login`, e transição para `authenticated` e `unauthenticated`.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: novos testes de `app.spec.ts` e suíte existente passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(frontend): show boot skeleton during initial auth check`

---

### T10: Add `GroupedTransactionsResponse` interface to `api.models.ts`

**What**: Adicionar a interface `GroupedTransactionsResponse { incomes: Transaction[]; expenses: Transaction[]; }` em `frontend/src/app/core/models/api.models.ts`.
**Where**: `frontend/src/app/core/models/api.models.ts`
**Depends on**: None
**Reuses**: Interface `Transaction` existente em `api.models.ts`
**Requirement**: UXM-01, UXM-03

**Done when**:

- [x] `GroupedTransactionsResponse` está exportada com campos `incomes` e `expenses` (`Transaction[]`).
- [x] Gate check passes: `cd frontend && npm run lint && npm run build`

**Tests**: none
**Gate**: build
**Commit**: `feat(frontend): add GroupedTransactionsResponse model`

---

### T11: Update `BudgetsStoreService` for grouped response, `loadingTransactions` and sequence guards

**What**: Atualizar `BudgetsStoreService` para consumir `GroupedTransactionsResponse`, expor `incomes`, `expenses`, `transactions` computado (`[...incomes(), ...expenses()]`), `loadingTransactions`, limpeza imediata ao trocar `budgetId` e contadores monotônicos (`detailRequestSeq`, `txnsRequestSeq`), atualizando `budgets-store.service.spec.ts` e as chamadas `store.transactions.set(...)` em `budget-detail-page.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/budgets-store.service.ts`
**Depends on**: T10
**Reuses**: `GroupedTransactionsResponse` e sinais existentes de `BudgetsStoreService`
**Requirement**: UXM-03, UXM-14, UXM-16

**Done when**:

- [x] `fetchFilteredTransactions` consome `GroupedTransactionsResponse` e `transactions()` retorna `[...incomes(), ...expenses()]`.
- [x] Troca de `budgetId` limpa `currentDetail`, `incomes` e `expenses` antes do novo fetch; respostas com `seq` obsoleto são ignoradas e não desligam `loading*`.
- [x] Falhas HTTP limpam `loadingDetail`/`loadingTransactions` via `finally` quando `seq` for o mais recente.
- [x] `budgets-store.service.spec.ts` cobre resposta agrupada, `loadingTransactions`, resposta fora de ordem, troca de `budgetId` e erro HTTP; `budget-detail-page.component.spec.ts` usa `incomes.set`/`expenses.set`.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: todos os testes de store e página passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(budgets): handle grouped transactions and stale-response guards`

---

### T12: Update `BudgetDetailPageComponent` with mobile KPI card, collapsible filters, continuous list and skeletons

**What**: Implementar em `BudgetDetailPageComponent`: card único consolidado de KPIs em `< md` (`mobile-summary-*`, `mobile-expense-paid-progress`, `mobile-kpi-planned-info-balance`, `min-w-0`), grid de 3 cards preservado em `md+`, ordem das abas `Todas | Receitas | Despesas`, filtros avançados recolhíveis em `< lg` com botão `"Filtros"` (`aria-expanded`) e badge contador via `lg:contents`, lista contínua sem cabeçalhos de seção e skeletons de carregamento inicial/troca de orçamento (`isInitialLoading`) e de filtro (`isTransactionsLoading`), atualizando `budget-detail-page.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/budget-detail-page.component.ts`
**Depends on**: T11
**Reuses**: `ZSkeletonComponent`, `ZTooltipDirective`, `BudgetsStoreService`
**Requirement**: UXM-03, UXM-05, UXM-06, UXM-07, UXM-08, UXM-09, UXM-14, UXM-16

**Done when**:

- [x] Card único 2×2 cartesiano mobile (`md:hidden`, `data-testid="budget-summary-mobile-grid"`) exibe 4 quadrantes (`Receitas`, `Despesas`, `Saldo`, `Quitação/% pago`); grid `hidden md:grid md:grid-cols-3 gap-4` exibe 3 cards mais compactos (`p-4`, `text-2xl`) preservando testids desktop.
- [x] Abas exibem `Todas`, `Receitas`, `Despesas` nessa ordem.
- [x] Em `< lg`, `mobileFiltersOpen` inicia `false` atrás do botão `"Filtros"` com badge numérico contando filtros avançados ativos (`status`, `categoryId`, `beneficiaryId`, e `originId` quando `showOriginColumn()`); trocar para `Despesas` limpa `originId` e decrementa o contador.
- [x] Skeleton inicial cobre título, KPIs e lista sem mostrar `"Nenhum lançamento encontrado"` nem dados obsoletos; reload de filtro mostra skeleton apenas na área de lançamentos.
- [x] `budget-detail-page.component.spec.ts` valida KPI mobile/desktop, ordem contínua Receitas → Despesas, filtros recolhíveis + contador e ambos os estados de skeleton.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: todos os testes de `BudgetDetailPageComponent` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(budgets): add compact mobile KPI, collapsible filters and skeletons`

---

### T13: Add structured skeletons to `DashboardPageComponent`

**What**: Adicionar `data-testid="dashboard-skeleton"` com placeholders de controles do cabeçalho, 4 KPI cards e 4 painéis de gráficos usando `<z-skeleton>` enquanto `store.loadingList() || store.loadingDetail() || (selectedBudgetId() !== null && detail()?.id !== selectedBudgetId())`, com testes em `dashboard-page.component.spec.ts`.
**Where**: `frontend/src/app/features/dashboard/dashboard-page.component.ts`
**Depends on**: None
**Reuses**: `ZSkeletonComponent` e sinais de `BudgetsStoreService`
**Requirement**: UXM-13, UXM-16

**Done when**:

- [x] Enquanto carrega orçamentos ou detalhe correspondente ao mês selecionado, `dashboard-skeleton` exibe placeholders de topo, 4 KPIs e 4 gráficos sem dados obsoletos nem empty state prematuro.
- [x] `dashboard-page.component.spec.ts` valida exibição durante loading, remoção ao carregar e liberação em erro.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: todos os testes de `DashboardPageComponent` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(dashboard): add structural loading skeletons`

---

### T14: Upgrade `BudgetListPageComponent` loading state to structured `<z-skeleton>` cards

**What**: Substituir os blocos vazios `h-52` de carregamento em `BudgetListPageComponent` por cards estruturados com `<z-skeleton>` (`data-testid="budgets-list-skeleton"`), com testes em `budget-list-page.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/budget-list-page.component.ts`
**Depends on**: T13
**Reuses**: `ZSkeletonComponent` e grade existente em `BudgetListPageComponent`
**Requirement**: UXM-15, UXM-16

**Done when**:

- [x] Durante `store.loadingList() && store.budgets().length === 0`, `budgets-list-skeleton` exibe cards estruturados com `<z-skeleton>`.
- [x] `budget-list-page.component.spec.ts` valida skeleton durante loading e limpeza após resposta ou erro.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: todos os testes de `BudgetListPageComponent` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(budgets): use structured skeleton cards on budget list`

---

### T15: Add structured card skeletons to `RecurrencesPageComponent`

**What**: Renderizar `data-testid="recurrences-skeleton"` com cards estruturados `<z-skeleton>` enquanto `store.loading()` for `true`, evitando flash de `"Nenhuma recorrência cadastrada ainda."`, com testes em `recurrences-page.component.spec.ts`.
**Where**: `frontend/src/app/features/recurrences/recurrences-page.component.ts`
**Depends on**: T14
**Reuses**: `ZSkeletonComponent` e grid de cards de `RecurrencesPageComponent`
**Requirement**: UXM-15, UXM-16

**Done when**:

- [x] Durante carga inicial e recarga de filtros (`store.loading()`), `recurrences-skeleton` é exibido no lugar do empty state ou cards antigos.
- [x] `recurrences-page.component.spec.ts` valida skeleton em loading, remoção ao concluir e limpeza em erro.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: todos os testes de `RecurrencesPageComponent` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(recurrences): add structured loading skeletons`

---

### T16: Add structured card skeletons to `CatalogPageComponent`

**What**: Renderizar `data-testid="catalog-skeleton"` por aba ativa enquanto `store.loadingCategories() && store.categories().length === 0` ou `store.loadingBeneficiaries() && store.beneficiaries().length === 0`, omitindo `(0)` no rótulo da aba durante o carregamento inicial, com testes em `catalog-page.component.spec.ts`.
**Where**: `frontend/src/app/features/catalog/catalog-page.component.ts`
**Depends on**: T15
**Reuses**: `ZSkeletonComponent` e sinais `loadingCategories`/`loadingBeneficiaries` de `CatalogStoreService`
**Requirement**: UXM-15, UXM-16

**Done when**:

- [x] Abas de categorias e beneficiários exibem `catalog-skeleton` durante carga inicial e não exibem `(0)` prematuro.
- [x] `catalog-page.component.spec.ts` valida skeletons em ambas as abas, transição para conteúdo e limpeza em erro.
- [x] Gate check passes: `cd frontend && npm run lint && npm test -- --watch=false`
- [x] Test count: todos os testes de `CatalogPageComponent` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `feat(catalog): add structured loading skeletons`

---

### T17: Update E2E tests for grouped contract, mobile UX and loading skeletons

**What**: Atualizar `resetTestData` em `frontend/e2e/lumo-mvp.spec.ts` para ler `{ incomes, expenses }` e adicionar verificações E2E desktop e mobile cobrindo ordenação contínua Receitas → Despesas (`amount DESC`), altura do card consolidado mobile (`<= 210px` em `390x844`), filtros recolhíveis com contador, boot skeleton com aviso `"Conectando ao servidor..."` após `2000ms` e skeletons nas rotas autenticadas (incluindo cenário de erro).
**Where**: `frontend/e2e/lumo-mvp.spec.ts`
**Depends on**: T16
**Reuses**: Infraestrutura Playwright desktop + mobile em `frontend/playwright.config.ts` e `frontend/e2e/lumo-mvp.spec.ts`
**Requirement**: UXM-01, UXM-02, UXM-03, UXM-05, UXM-06, UXM-07, UXM-08, UXM-09, UXM-11, UXM-12, UXM-13, UXM-14, UXM-15, UXM-16

**Done when**:

- [x] `resetTestData` itera sobre `incomes` e `expenses` do payload agrupado.
- [x] Cenários E2E validam `amount DESC` contínuo sem cabeçalhos de seção, altura do card mobile `<= 210px` em `390x844`, overflow horizontal zero, filtros recolhíveis com contador e abertura em desktop inline.
- [x] Cenários com interceptação `page.route` validam boot skeleton em `/dashboard` e `/login` com aviso `"Conectando ao servidor..."` após `> 2000ms`, skeletons nas 5 páginas e saída de skeleton em erro `500`.
- [x] Gate check passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false && npx playwright test --reporter=list`
- [x] Test count: todos os cenários Playwright desktop e mobile passam sem erros de console.

**Tests**: e2e
**Gate**: full
**Commit**: `test(e2e): verify grouped ordering, mobile KPI and skeletons`

---

### T18: Document grouped transactions contract in `docs/api-rest.md`

**What**: Atualizar `docs/api-rest.md` documentando o retorno `{ "incomes": [...], "expenses": [...] }` e a ordenação `amount DESC, due_date ASC NULLS LAST, created_at ASC` em `GET /api/v1/budgets/{budgetId}/transactions`.
**Where**: `docs/api-rest.md`
**Depends on**: T17
**Reuses**: Tabela de endpoints existente em `docs/api-rest.md`
**Requirement**: UXM-01, UXM-02

**Done when**:

- [x] `docs/api-rest.md` documenta `{ incomes, expenses }`, ordenação `amount DESC` com desempate e filtros preservados.
- [x] Gate check passes: `cd backend && ./mvnw test-compile && cd ../frontend && npm run lint && npm run build`

**Tests**: none
**Gate**: build
**Commit**: `docs(api): document grouped transactions response and ordering`

---

## Checks

**C1** - `GET /api/v1/budgets/{budgetId}/transactions` returns HTTP `200` with `{ "incomes": [...], "expenses": [...] }`, each sorted by `amount DESC, due_date ASC NULLS LAST, created_at ASC` (UXM-01, AC 1)
Proof: run backend-it | TransactionResourceIT

**C2** - Query filters (`type`, `status`, `categoryId`, `beneficiaryId`, `originId`, `search`) apply before partitioning and return `[]` for excluded groups (UXM-02, AC 2)
Proof: run backend-it | TransactionResourceIT

**C3** - `/budgets/:id` displays all `incomes` followed immediately by all `expenses` in a single continuous list without section headers (UXM-03, AC 3)
Proof: run frontend-unit | BudgetDetailPageComponent

**C4** - Non-existent `budgetId` returns `404` and unauthenticated calls return `401` in `application/problem+json` while domain stays pure Java (UXM-04, AC 4)
Proof: run backend-unit | CleanArchitectureArchTest

**C5** - On mobile `< 768px` (`390x844`), `/budgets/:id` renders one consolidated KPI card (`budget-summary-mobile-card`) with Saldo on top, Receitas/Despesas in 2 columns and `% pago` bar, with height `<= 210px` (UXM-05, AC 1)
Proof: run frontend-unit | BudgetDetailPageComponent

**C6** - On `>= 768px`, `/budgets/:id` preserves the 3-column KPI cards layout with tooltips and progress bar (UXM-06, AC 2)
Proof: run frontend-unit | BudgetDetailPageComponent

**C7** - On `< 1024px`, `/budgets/:id` keeps type tabs (`Todas`, `Receitas`, `Despesas`) and search visible while collapsing advanced filters behind `"Filtros"` with `aria-expanded="false"` (UXM-07, AC 3)
Proof: run frontend-unit | BudgetDetailPageComponent

**C8** - Clicking `"Filtros"` toggles `#budget-advanced-filters`, updates `aria-expanded` and shows active filter count badge when `>= 1` advanced filter is active (UXM-08, AC 4)
Proof: run frontend-unit | BudgetDetailPageComponent

**C9** - On `>= 1024px`, all filter controls display inline via `lg:contents` without toggle click (UXM-09, AC 5)
Proof: run frontend-unit | BudgetDetailPageComponent

**C10** - `<z-skeleton>` exists in `shared/ui/skeleton/`, is exported from `shared/ui/index.ts`, supports Light/Dark modes, `aria-hidden="true"` and `motion-reduce:animate-none` (UXM-10, AC 1)
Proof: run frontend-unit | ZSkeletonComponent

**C11** - While `AuthService.status() === 'loading'`, `App` renders `<app-boot-skeleton>` (`shell` mode on private routes, `login` mode on `/login`) (UXM-11, AC 2)
Proof: run frontend-unit | AppBootSkeletonComponent

**C12** - After `2000ms` pending session load, `<app-boot-skeleton>` displays `"Conectando ao servidor..."` with `role="status"` and `aria-live="polite"` and cleans up timer on destroy (UXM-12, AC 3)
Proof: run frontend-unit | AppBootSkeletonComponent

**C13** - While loading budgets or mismatched selected detail, `/dashboard` renders `dashboard-skeleton` with header, 4 KPI and 4 chart skeletons (UXM-13, AC 1)
Proof: run frontend-unit | DashboardPageComponent

**C14** - While loading initial detail or switching `:id`, `/budgets/:id` renders title, KPI and list skeletons; during filter reload, renders list skeleton keeping KPIs stable and ignoring stale responses (UXM-14, AC 2)
Proof: run frontend-unit | BudgetsStoreService

**C15** - `/budgets`, `/recurrences` and `/catalog` render structured card skeletons during loading without flashing empty states or `(0)` tab counts (UXM-15, AC 3)
Proof: run frontend-unit | RecurrencesPageComponent

**C16** - API failures clear loading state on boot and all pages so the UI never remains stuck on a skeleton (UXM-16, AC 4)
Proof: run frontend-unit | BudgetsStoreService

---

## Handoff

**Settled mid-build:** none
**Dispatched:** none
**Walked:** none

---

## Phase Execution Map

```
Phase 1 → Phase 2 → Phase 3 → Phase 4

Phase 1:  T1 → T2 → T3 → T4 → T5
Phase 2:  T6 → T7 → T8 → T9
Phase 3:  T10 → T11 → T12
Phase 4:  T13 → T14 → T15 → T16 → T17 → T18
```

---

## Task Granularity Check

| Task | Scope | Status |
| --- | --- | --- |
| T1 | 1 port interface (`TransactionQueryPort.java`) | ✅ Granular |
| T2 | 1 query adapter (`TransactionQueryAdapter.java`) + IT | ✅ Granular |
| T3 | 1 use case (`ListBudgetTransactionsUseCase.java`) + unit test | ✅ Granular |
| T4 | 1 REST resource (`BudgetTransactionResource.java`) + ITs | ✅ Granular |
| T5 | 1 cleanup in use case (`ListBudgetTransactionsUseCase.java`) | ✅ Granular |
| T6 | 1 shared UI component (`z-skeleton.component.ts`) + spec | ✅ Granular |
| T7 | 1 barrel file (`shared/ui/index.ts`) | ✅ Granular |
| T8 | 1 layout component (`app-boot-skeleton.component.ts`) + spec | ✅ Granular |
| T9 | 1 root component (`app.ts`) + spec | ✅ Granular |
| T10 | 1 model file (`api.models.ts`) | ✅ Granular |
| T11 | 1 store service (`budgets-store.service.ts`) + specs | ✅ Granular |
| T12 | 1 page component (`budget-detail-page.component.ts`) + spec | ✅ Granular |
| T13 | 1 page component (`dashboard-page.component.ts`) + spec | ✅ Granular |
| T14 | 1 page component (`budget-list-page.component.ts`) + spec | ✅ Granular |
| T15 | 1 page component (`recurrences-page.component.ts`) + spec | ✅ Granular |
| T16 | 1 page component (`catalog-page.component.ts`) + spec | ✅ Granular |
| T17 | 1 E2E suite (`lumo-mvp.spec.ts`) | ✅ Granular |
| T18 | 1 doc file (`docs/api-rest.md`) | ✅ Granular |

---

## Diagram-Definition Cross-Check

| Task | Depends On (task body) | Diagram Shows | Status |
| --- | --- | --- | --- |
| T1 | None | Phase 1 start | ✅ Match |
| T2 | T1 | T1 → T2 | ✅ Match |
| T3 | T2 | T2 → T3 | ✅ Match |
| T4 | T3 | T3 → T4 | ✅ Match |
| T5 | T4 | T4 → T5 | ✅ Match |
| T6 | None | Phase 2 start | ✅ Match |
| T7 | T6 | T6 → T7 | ✅ Match |
| T8 | T7 | T7 → T8 | ✅ Match |
| T9 | T8 | T8 → T9 | ✅ Match |
| T10 | None | Phase 3 start | ✅ Match |
| T11 | T10 | T10 → T11 | ✅ Match |
| T12 | T11 | T11 → T12 | ✅ Match |
| T13 | None | Phase 4 start | ✅ Match |
| T14 | T13 | T13 → T14 | ✅ Match |
| T15 | T14 | T14 → T15 | ✅ Match |
| T16 | T15 | T15 → T16 | ✅ Match |
| T17 | T16 | T16 → T17 | ✅ Match |
| T18 | T17 | T17 → T18 | ✅ Match |

---

## Test Co-location Validation

| Task | Code Layer Created/Modified | Matrix Requires | Task Says | Status |
| --- | --- | --- | --- | --- |
| T1 | Backend Query Port / DTO | none | none | ✅ OK |
| T2 | Backend Persistence Query Adapter | integration | integration | ✅ OK |
| T3 | Backend Application Use Case | unit | unit | ✅ OK |
| T4 | Backend REST Resource | integration | integration | ✅ OK |
| T5 | Backend Application Use Case | unit | unit | ✅ OK |
| T6 | Frontend Shared UI Component | unit | unit | ✅ OK |
| T7 | Frontend Barrel Exports | none | none | ✅ OK |
| T8 | Frontend Layout Component | unit | unit | ✅ OK |
| T9 | Frontend Root Component | unit | unit | ✅ OK |
| T10 | Frontend Models | none | none | ✅ OK |
| T11 | Frontend Store & Services | unit | unit | ✅ OK |
| T12 | Frontend Page Component | unit | unit | ✅ OK |
| T13 | Frontend Page Component | unit | unit | ✅ OK |
| T14 | Frontend Page Component | unit | unit | ✅ OK |
| T15 | Frontend Page Component | unit | unit | ✅ OK |
| T16 | Frontend Page Component | unit | unit | ✅ OK |
| T17 | Frontend Full-Stack E2E | e2e | e2e | ✅ OK |
| T18 | Documentation | none | none | ✅ OK |
