# Mobile UX, Transactions Ordering & Loading Skeletons Design

**Spec**: `.specs/features/13-mobile-ux-transactions-skeletons/spec.md`
**Status**: Draft

---

## Architecture Overview

A feature entrega quatro mudanças coordenadas respeitando todas as decisões arquiteturais ativas em `.specs/STATE.md` (`AD-003`, `AD-004`, `AD-005`, `AD-007`, `AD-010`, `AD-011`, `AD-014`), sem substituir nenhum ADR:

1. **Contrato agrupado e ordenação por valor no backend**: `GET /api/v1/budgets/{budgetId}/transactions` passa a retornar `{ "incomes": [...], "expenses": [...] }`, ambos ordenados em SQL por `amount DESC, due_date ASC NULLS LAST, created_at ASC`. O domínio (`io.github.tiaggofg.lumo.domain..`) permanece 100% Java puro (`AD-003`).
2. **Primitivo ZardUI `<z-skeleton>` e boot skeleton de cold start**: novo componente reutilizável em `frontend/src/app/shared/ui/skeleton/` e `<app-boot-skeleton>` exibido imediatamente por `App` enquanto `AuthService.status() === 'loading'` (quando `authGuard`/`guestGuard` aguardam `GET /api/v1/auth/me` durante o *cold start* do Neon), com aviso discreto `"Conectando ao servidor..."` após `2000ms`.
3. **Mobile UX na tela de lançamentos (`/budgets/:id`)**: card único consolidado de KPIs em `< md` (`<= 210px` em `390px`), filtros avançados recolhíveis em `< lg` atrás do botão `"Filtros"` com contador, abas alinhadas (`Todas`, `Receitas`, `Despesas`), lista única contínua `[...incomes, ...expenses]` sem cabeçalhos de seção e guarda contra respostas fora de ordem.
4. **Skeletons estruturais nas demais páginas**: `/dashboard`, `/budgets`, `/budgets/:id`, `/recurrences` e `/catalog` renderizam skeletons compatíveis com o layout real durante carregamento e liberam o estado em caso de erro.

```mermaid
sequenceDiagram
    actor U as Usuário
    participant A as App / BootSkeleton
    participant AS as AuthService
    participant G as authGuard / guestGuard
    participant API as Backend Quarkus
    participant DB as PostgreSQL (Neon)

    U->>A: Abre Lumo
    A->>A: authService.status() === 'loading'
    A-->>U: Renderiza <app-boot-skeleton mode="shell|login">
    G->>AS: ensureSessionLoaded()
    AS->>API: GET /api/v1/auth/me
    Note over A,U: Se > 2000ms pendente, exibe "Conectando ao servidor..."
    API->>DB: Valida sessão (cold start se idle)
    DB-->>API: Resultado ou erro
    API-->>AS: 200 AuthUser ou 401/erro
    AS-->>A: status = 'authenticated' | 'unauthenticated'
    A-->>U: Remove skeleton e renderiza AppShell ou LoginPage
```

```mermaid
sequenceDiagram
    participant P as BudgetDetailPage
    participant S as BudgetsStoreService
    participant R as BudgetTransactionResource
    participant UC as ListBudgetTransactionsUseCase
    participant Q as TransactionQueryAdapter
    participant DB as PostgreSQL

    P->>S: loadBudgetDetail(budgetId) / updateFilters()
    Note over S: Incrementa seq; limpa dados obsoletos se budgetId mudou
    S->>R: GET /api/v1/budgets/{id}/transactions?filtros
    R->>UC: executeGrouped(budgetId, filtros...)
    UC->>Q: findByBudgetWithFilters(budgetId, filtros...)
    Q->>DB: SELECT ... ORDER BY t.amount DESC, t.due_date ASC NULLS LAST, t.created_at ASC
    DB-->>Q: Linhas filtradas e ordenadas
    Q-->>UC: List<TransactionOutput>
    UC-->>R: GroupedTransactionsOutput(incomes, expenses)
    R-->>S: 200 { incomes: [...], expenses: [...] }
    Note over S: Ignora resposta se seq != latestSeq
    S-->>P: transactions = computed(() => [...incomes(), ...expenses()])
    P-->>P: Lista única contínua (sem cabeçalhos de seção)
```

---

## Code Reuse Analysis

### Existing Components to Leverage

| Component | Location | How to Use |
| --- | --- | --- |
| `TransactionQueryPort` | `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/TransactionQueryPort.java` | Adicionar `record GroupedTransactionsOutput(List<TransactionOutput> incomes, List<TransactionOutput> expenses)` |
| `TransactionQueryAdapter` | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/transaction/TransactionQueryAdapter.java` | Atualizar cláusula `ORDER BY` preservando joins e filtros existentes |
| `ListBudgetTransactionsUseCase` | `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/ListBudgetTransactionsUseCase.java` | Particionar resultado SQL em `incomes` e `expenses` preservando validação `404` |
| `BudgetTransactionResource` | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/BudgetTransactionResource.java` | Retornar `GroupedTransactionsOutput` em `listByBudget` |
| `AuthService` | `frontend/src/app/core/auth/auth.service.ts` | Reutilizar signal `status()` (`'loading' \| 'authenticated' \| 'unauthenticated'`) sem alterar o guard |
| `SIDEBAR_COLLAPSED_STORAGE_KEY` | `frontend/src/app/core/layout/app-shell.component.ts` | Alinhar largura da sidebar do boot skeleton (`lg:w-20` vs `lg:w-68`) |
| `ZTooltipDirective` | `frontend/src/app/shared/ui/tooltip/z-tooltip.directive.ts` | Reutilizar no tooltip informativo do Saldo Previsto no card consolidado mobile |
| `shared/ui/index.ts` | `frontend/src/app/shared/ui/index.ts` | Exportar `ZSkeletonComponent` seguindo o padrão ZardUI (`AD-010`) |
| `BudgetsStoreService` | `frontend/src/app/features/budgets/budgets-store.service.ts` | Evoluir para `{ incomes, expenses }`, `transactions` computado, `loadingTransactions` e sequence guards |
| `DashboardPageComponent`, `BudgetListPageComponent`, `RecurrencesPageComponent`, `CatalogPageComponent` | `frontend/src/app/features/**` | Reaproveitar `<z-skeleton>` nos estados de carregamento |

### Integration Points

| System | Integration Method |
| --- | --- |
| REST API `/api/v1/budgets/{budgetId}/transactions` | Quebra controlada do formato plano para objeto `{ incomes, expenses }`, mantendo query params, `401` e `404` RFC 9457 |
| Bootstrap Angular (`app.ts`) | Renderização condicional de `<app-boot-skeleton>` sobre `authService.status() === 'loading'` |
| Tailwind CSS v4 + ZardUI | Tokens `slate-*`, `animate-pulse` e `motion-reduce:animate-none` com suporte a Light e Dark Mode |

---

## Components

### 1. Backend Grouped Transactions (`TransactionQueryPort`, `TransactionQueryAdapter`, `ListBudgetTransactionsUseCase`, `BudgetTransactionResource`)

- **Purpose**: Retornar receitas e despesas separadas e ordenadas por `amount DESC` com desempate determinístico, mantendo regras de filtro e erros RFC 9457.
- **Location**:
  - `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/TransactionQueryPort.java`
  - `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/transaction/TransactionQueryAdapter.java`
  - `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/ListBudgetTransactionsUseCase.java`
  - `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/BudgetTransactionResource.java`
- **Interfaces**:
  - `TransactionQueryPort.GroupedTransactionsOutput(List<TransactionOutput> incomes, List<TransactionOutput> expenses)`
  - `ListBudgetTransactionsUseCase.executeGrouped(UUID budgetId, TransactionType type, TransactionStatus status, UUID categoryId, UUID beneficiaryId, UUID originId, String search): GroupedTransactionsOutput`
  - Transição segura sem quebra de compilação: `executeGrouped(...)` é adicionado em T3 enquanto `execute(...)` permanece ativo até T4 migrar `BudgetTransactionResource`; T5 remove o método legado `execute(...)`.
  - `BudgetTransactionResource.listByBudget(...)`: retorna `TransactionQueryPort.GroupedTransactionsOutput`.
- **Dependencies**: `MonthlyBudgetRepository`, `TransactionQueryPort`, `EntityManager`.
- **Reuses**: Filtros SQL dinâmicos e `ResourceNotFoundException` já existentes.

### 2. ZardUI Skeleton Primitive (`ZSkeletonComponent`)

- **Purpose**: Fornecer bloco visual reutilizável de carregamento compatível com Light/Dark Mode e acessibilidade de movimento reduzido.
- **Location**: `frontend/src/app/shared/ui/skeleton/z-skeleton.component.ts` (exportado por `frontend/src/app/shared/ui/index.ts`).
- **Interfaces**:
  - Selector: `z-skeleton`
  - `styleClass = input<string>('')`
  - `shape = input<'rect' | 'circle' | 'pill'>('rect')`
  - Renderiza `aria-hidden="true"` com `bg-slate-200/80 dark:bg-slate-800/80 animate-pulse motion-reduce:animate-none`.
- **Dependencies**: Angular standalone + Tailwind CSS v4.
- **Reuses**: Convenção de primitivos de `frontend/src/app/shared/ui/`.

### 3. Cold-Start Boot Skeleton (`AppBootSkeletonComponent` + `App`)

- **Purpose**: Eliminar a tela vazia enquanto `GET /api/v1/auth/me` aguarda o Neon acordar e exibir aviso discreto após `2000ms`.
- **Location**: `frontend/src/app/core/layout/app-boot-skeleton.component.ts` e `frontend/src/app/app.ts`.
- **Interfaces**:
  - `mode = input<'shell' | 'login'>('shell')`
  - `slowThresholdMs = input<number>(2000)`
  - `showSlowConnectionNotice = signal(false)` gerenciado por `setTimeout` limpo em `DestroyRef.onDestroy`.
  - Modo `shell` (`data-testid="boot-shell-skeleton"`, `aria-busy="true"`): topbar dark mobile (`lg:hidden`), sidebar dark desktop (`hidden lg:flex`, lendo `SIDEBAR_COLLAPSED_STORAGE_KEY` via `try/catch`) e placeholders de conteúdo.
  - Modo `login` (`data-testid="boot-login-skeleton"`, `aria-busy="true"`): card centralizado no formato da tela de login.
  - Aviso (`data-testid="boot-slow-notice"`, `role="status"`, `aria-live="polite"`): `"Conectando ao servidor..."`.
  - Em `App`: injeta `AuthService` e `DOCUMENT`, computa `isLoginBoot = computed(() => this.document.location?.pathname === '/login')` e exibe `<app-boot-skeleton [mode]="isLoginBoot() ? 'login' : 'shell'" />` enquanto `authService.status() === 'loading'`.
- **Dependencies**: `AuthService`, `ZSkeletonComponent`, `SIDEBAR_COLLAPSED_STORAGE_KEY`.
- **Reuses**: Layout base de `AppShellComponent` e `LoginPageComponent`.

### 4. Grouped Store & Stale-Response Guard (`api.models.ts`, `BudgetsStoreService`)

- **Purpose**: Consumir `{ incomes, expenses }`, expor lista contínua ordenada via `computed`, rastrear `loadingTransactions` e descartar respostas obsoletas.
- **Location**: `frontend/src/app/core/models/api.models.ts` e `frontend/src/app/features/budgets/budgets-store.service.ts`.
- **Interfaces**:
  - `GroupedTransactionsResponse { incomes: Transaction[]; expenses: Transaction[]; }`
  - `incomes = signal<Transaction[]>([])`
  - `expenses = signal<Transaction[]>([])`
  - `transactions = computed(() => [...this.incomes(), ...this.expenses()])`
  - `loadingTransactions = signal<boolean>(false)`
  - Contadores monotônicos `detailRequestSeq` e `txnsRequestSeq`: ao trocar de `budgetId` (`currentDetail()?.id !== budgetId`), limpa `currentDetail`, `incomes` e `expenses` antes do fetch; respostas com `seq` antigo são descartadas e não encerram `loadingDetail`/`loadingTransactions`.
- **Dependencies**: `HttpClient`, `firstValueFrom`.
- **Reuses**: Métodos existentes de CRUD e filtros em `BudgetsStoreService`.

### 5. Budget Detail Mobile KPI, Collapsible Filters & Skeletons (`BudgetDetailPageComponent`)

- **Purpose**: Compactar KPIs e filtros no mobile, alinhar abas, exibir lista contínua (`Receitas` → `Despesas`) e mostrar skeletons sem dados obsoletos.
- **Location**: `frontend/src/app/features/budgets/budget-detail-page.component.ts`.
- **Interfaces**:
  - **KPI Mobile (`md:hidden`, `data-testid="budget-summary-mobile-grid"`, altura `<= 210px` em `390px`)**: card único arredondado dividido internamente em grade 2×2 cartesiana (`grid-cols-2` com divisores internos `border-r`/`border-b`) exibindo 4 quadrantes (`mobile-kpi-card-income`, `mobile-kpi-card-expense`, `mobile-kpi-card-balance` com `[zTooltip]` `mobile-kpi-planned-info-balance`, e `mobile-kpi-card-progress` com barra `mobile-expense-paid-progress` e contagem pagos/abertos). Usa `data-testid="mobile-summary-*"` dedicados para evitar colisão em strict mode do Playwright.
  - **KPI Desktop (`hidden md:grid md:grid-cols-3 gap-4`, `data-testid="budget-summary-cards"`)**: 3 cards lado a lado mais compactos (`p-4`, `text-2xl`), preservando todos os `data-testid` existentes (`summary-planned-*`, `summary-realized-*`, `kpi-footer-*`, `expense-paid-progress`, `budget-kpi-planned-info-*`).
  - **Abas**: `Todas`, `Receitas`, `Despesas`.
  - **Filtros recolhíveis (`< lg`)**: `mobileFiltersOpen = signal(false)` e `activeAdvancedFiltersCount = computed(...)` contando `status`, `categoryId`, `beneficiaryId` e (quando `showOriginColumn()`) `originId`. O container de busca + botão `"Filtros"` usa `flex items-center gap-2 lg:contents`; o container `#budget-advanced-filters` (`data-testid="budget-advanced-filters"`) alterna entre `hidden lg:contents` e `grid grid-cols-2 gap-3 lg:contents`, evitando duplicação de selects e IDs no DOM.
  - **Skeletons**: `isInitialLoading = computed(() => this.store.loadingDetail() && this.detail()?.id !== this.id())` exibe `budget-title-skeleton`, `budget-kpi-skeleton` e `budget-transactions-skeleton`; `isTransactionsLoading = computed(() => this.isInitialLoading() || this.store.loadingTransactions())` exibe skeleton apenas na lista de lançamentos durante troca de filtro/aba, sem exibir `"Nenhum lançamento encontrado"`.
- **Dependencies**: `BudgetsStoreService`, `CatalogStoreService`, `ZSkeletonComponent`, `ZTooltipDirective`.
- **Reuses**: Tabela desktop, cards mobile, drawers e diálogos existentes.

### 6. Remaining Page Skeletons

- **Purpose**: Padronizar skeletons estruturais compatíveis com o layout real em todas as demais rotas autenticadas.
- **Location**:
  - `frontend/src/app/features/dashboard/dashboard-page.component.ts`
  - `frontend/src/app/features/budgets/budget-list-page.component.ts`
  - `frontend/src/app/features/recurrences/recurrences-page.component.ts`
  - `frontend/src/app/features/catalog/catalog-page.component.ts`
- **Interfaces**:
  - `/dashboard` (`data-testid="dashboard-skeleton"`): exibido enquanto `store.loadingList() || store.loadingDetail() || (selectedBudgetId() !== null && detail()?.id !== selectedBudgetId())`; renderiza placeholders de controles do topo, 4 KPIs e 4 gráficos.
  - `/budgets` (`data-testid="budgets-list-skeleton"`): substitui blocos vazios `h-52` por cards estruturados com `<z-skeleton>`.
  - `/recurrences` (`data-testid="recurrences-skeleton"`): exibido enquanto `store.loading()`, evitando flash de `"Nenhuma recorrência cadastrada ainda."`.
  - `/catalog` (`data-testid="catalog-skeleton"`): exibido por aba ativa enquanto `store.loadingCategories() && store.categories().length === 0` ou `store.loadingBeneficiaries() && store.beneficiaries().length === 0`, omitindo `(0)` no rótulo da aba durante o carregamento inicial.
- **Dependencies**: `ZSkeletonComponent` e stores existentes.
- **Reuses**: Grids e classes de card já usadas nas respectivas páginas.

---

## Data Models

### Backend (`TransactionQueryPort.GroupedTransactionsOutput`)

```java
record GroupedTransactionsOutput(
        List<TransactionOutput> incomes,
        List<TransactionOutput> expenses
) {
}
```

### Frontend (`GroupedTransactionsResponse`)

```typescript
export interface GroupedTransactionsResponse {
  incomes: Transaction[];
  expenses: Transaction[];
}
```

**Relationships**: Ambas as listas reutilizam integralmente o formato de `TransactionOutput` / `Transaction` (incluindo `originId` e `originName` de `AD-014`).

---

## Error Handling Strategy

| Error Scenario | Handling | User Impact |
| --- | --- | --- |
| `GET /api/v1/auth/me` falha por rede, timeout, `401` ou `5xx` no cold start | `AuthService` define `status = 'unauthenticated'` e `AppBootSkeletonComponent` cancela o timer de `2000ms` | Skeleton desaparece imediatamente e o roteador redireciona para `/login` |
| `GET /api/v1/budgets/{id}/transactions` com `budgetId` inexistente ou sem auth | `ListBudgetTransactionsUseCase` lança `ResourceNotFoundException` (`404`); `AuthRequestFilter` retorna `401` | Resposta RFC 9457 (`application/problem+json`) preservada |
| Erro `4xx`/`5xx` ou falha de rede durante carregamento de página | Blocos `try ... finally` nas stores encerram `loading*`; `problemDetailInterceptor` exibe toast | Página nunca fica presa em skeleton e usuário vê mensagem de erro clara |
| Respostas fora de ordem em troca rápida de filtro ou orçamento | Contadores `detailRequestSeq` / `txnsRequestSeq` descartam respostas antigas | Lista e KPIs exibem sempre o último filtro/orçamento solicitado |

---

## Risks & Concerns

| Concern | Location (file:line) | Impact | Mitigation |
| --- | --- | --- | --- |
| Colisão de `data-testid` em modo estrito do Playwright ao duplicar KPIs para mobile e desktop | `frontend/src/app/features/budgets/budget-detail-page.component.ts:106` e `frontend/e2e/lumo-mvp.spec.ts:516` | Testes Playwright falham por strict mode violation | Usar prefixo `mobile-` nos testids do card consolidado `< md` e manter testids originais no grid `md+` |
| Mudança de contrato de `GET /api/v1/budgets/{id}/transactions` impacta testes e docs | `TransactionResourceIT.java:88`, `RecurringTransactionResourceIT.java:116`, `budgets-store.service.spec.ts:58`, `lumo-mvp.spec.ts:44`, `docs/api-rest.md:50` | Quebra de suítes de integração, unitárias e E2E | Atualizar backend + ITs em T3–T5, frontend em T10–T11, E2E em T17 e docs em T18 |
| `BudgetsStoreService.transactions` deixa de ser `WritableSignal` ao virar `computed` | `frontend/src/app/features/budgets/budget-detail-page.component.spec.ts:79,175,481` | Erro de compilação em `store.transactions.set(...)` | Atualizar os mocks de teste para `store.incomes.set(...)` / `store.expenses.set(...)` em T11 |
| Quebra intermediária de compilação ao alterar assinatura de `ListBudgetTransactionsUseCase.execute` | `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/ListBudgetTransactionsUseCase.java:28` | T3 falharia ao compilar antes de T4 atualizar `BudgetTransactionResource` | Adicionar `executeGrouped(...)` em T3, migrar o resource em T4 e remover `execute(...)` legado em T5 |
| Respostas atrasadas ao trocar rapidamente de orçamento ou aba/filtro | `frontend/src/app/features/budgets/budgets-store.service.ts:67` | Flash de dados antigos ou encerramento prematuro do skeleton | Implementar contadores monotônicos `detailRequestSeq` e `txnsRequestSeq` e limpar dados ao trocar `budgetId` |

---

## Tech Decisions (only non-obvious ones)

| Decision | Choice | Rationale |
| --- | --- | --- |
| Filtros avançados recolhíveis sem duplicação de DOM | `lg:contents` nos wrappers da linha de busca e do painel `#budget-advanced-filters` | Mantém IDs (`#filter-status`, `#filter-category`, `#filter-beneficiary`, `[data-testid="filter-origin"]`) únicos no DOM e preserva o grid inline de `lg+` sem montar `z-select` duas vezes |
| Testids separados no card KPI mobile | Prefixo `mobile-summary-*` / `mobile-kpi-*` / `mobile-expense-paid-progress` | Evita colisão de strict mode no Playwright e permite medir diretamente a altura do card mobile (`<= 210px`) sem interferir nas asserções desktop existentes |
| Boot skeleton acoplado a `AuthService.status() === 'loading'` | Renderizado em `App` acima do `<router-outlet />`, sem enfraquecer `authGuard` | Exibe feedback imediato durante cold start do Neon preservando proteção total de rotas privadas |
| Guarda contra respostas fora de ordem | Contadores monotônicos (`detailRequestSeq`, `txnsRequestSeq`) em `BudgetsStoreService` | Solução simples, determinística e sem dependências extras para eliminar race conditions em trocas rápidas de filtro ou orçamento |

> **Project-level decisions:** Nenhuma nova convenção de projeto exige novo `AD-NNN`; todas as escolhas seguem os ADRs ativos (`AD-003`, `AD-004`, `AD-005`, `AD-007`, `AD-010`, `AD-011`, `AD-014`).
