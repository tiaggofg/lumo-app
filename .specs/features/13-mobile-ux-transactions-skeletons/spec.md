# Mobile UX, Transactions Ordering & Loading Skeletons Specification

**Status**: Approved
**Approved**: 2026-12-29 - user: "está aprovado"

## Problem Statement

Na visualização mobile da tela de lançamentos (`/budgets/:id`), os 3 cards de KPI empilhados (~600px) somados aos filtros sempre expandidos (~310px) empurram a lista de lançamentos para fora da primeira dobra. Além disso, a listagem atual mistura receitas e despesas ordenadas apenas por vencimento, em vez de priorizar receitas primeiro e despesas em seguida ordenadas do maior para o menor valor. Por fim, com o banco PostgreSQL serverless (Neon) em *scale-to-zero*, a requisição inicial `GET /api/v1/auth/me` executada em `authGuard`/`guestGuard` deixa a tela totalmente vazia enquanto o banco acorda, e as páginas autenticadas carecem de skeletons estruturais durante o carregamento.

## Goals

- [x] Reduzir a altura ocupada pelos KPIs no mobile (`< md`) em `/budgets/:id` para `<= 210px` (viewport `390px`) via card único com grade 2×2 em plano cartesiano (`Receitas`, `Despesas`, `Saldo`, `Quitação/% pago`) e deixar os 3 cards desktop mais compactos, mantendo abas e busca visíveis e recolhendo filtros avançados atrás do botão `"Filtros"`.
- [x] Alterar `GET /api/v1/budgets/{budgetId}/transactions` para retornar `{ "incomes": [...], "expenses": [...] }` com ambos os arrays ordenados por `amount DESC`, renderizando receitas primeiro e despesas logo abaixo em lista única contínua na UI.
- [x] Eliminar a tela vazia no cold start do Neon exibindo um skeleton imediato do App Shell (ou card de login em `/login`) com aviso `"Conectando ao servidor..."` após `2000ms`.
- [x] Padronizar estados de carregamento com o primitivo ZardUI `<z-skeleton>` em todas as páginas autenticadas (`/dashboard`, `/budgets`, `/budgets/:id`, `/recurrences`, `/catalog`), sem exibir estados vazios prematuros nem dados obsoletos.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
| --- | --- |
| Seletor configurável de ordenação ou clique em cabeçalho de coluna | A ordenação fixa pedida é Receitas → Despesas por valor `DESC` |
| Cabeçalhos de seção ou subtotais visuais separando receitas e despesas | Rejeitado explicitamente pelo usuário na discussão (preferiu lista única contínua) |
| Alterações de schema SQL/Liquibase ou tuning adicional do Neon | Infraestrutura e pool Agroal já foram entregues em `12-neon-scale-to-zero` |
| Alteração na quantidade de KPIs ou layout de gráficos do `/dashboard` | Escopo no `/dashboard` limita-se ao skeleton de carregamento |
| Cache offline ou Service Worker/PWA para dados financeiros | Fora do escopo; o foco é feedback visual imediato durante carregamento real |

---

## Assumptions & Open Questions

Every ambiguity is resolved or recorded here - nothing is left silently unclear.

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Breakpoint do grid 2×2 compacto de KPIs | `< md` (`< 768px`) usa card único com grade 2×2 cartesiana (`Receitas`, `Despesas`, `Saldo`, `Quitação`); `>= md` mantém 3 cards lado a lado mais compactos (`p-4`, `text-2xl`) | Refinamento pós-teste visual do usuário mantendo folga vertical no mobile (`<= 210px`) e proporcionalidade no desktop | y |
| Breakpoint dos filtros avançados recolhíveis | `< lg` (`< 1024px`) recolhe selects atrás de `"Filtros"`; `>= lg` mantém inline | Reaproveita o mesmo breakpoint `lg:` usado para alternar entre cards mobile e tabela desktop em `BudgetDetailPageComponent` | y |
| Desempate determinístico na ordenação SQL | `ORDER BY t.amount DESC, t.due_date ASC NULLS LAST, t.created_at ASC` | Garante ordem estável entre requisições e testes automatizados quando dois lançamentos têm o mesmo valor | y |
| Ordem das abas de tipo em `/budgets/:id` | `Todas`, `Receitas`, `Despesas` | Alinha a sequência das abas à ordem exibida na lista (`incomes` antes de `expenses`) | y |
| Skeleton inicial quando a rota acessada é `/login` | Card de login centralizado em skeleton (sem sidebar autenticada) | Evita flash de layout autenticado caso o usuário não esteja logado ao acordar o servidor | y |
| Varredura de dimensões implícitas (auth, erro/timeout, concorrência/ordenação, demais dimensões) | `401`/`404` em RFC 9457 preservados (`UXM-04`); limpeza garantida de skeletons em erro (`UXM-16`); descarte de respostas fora de ordem em trocas rápidas de filtro/orçamento (Edge Case); ordenação determinística SQL (`UXM-01`); ciclo de vida de dados e observabilidade N/A para este escopo | Cobre todas as dimensões aplicáveis sem inventar requisitos fora do escopo | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Contrato Agrupado e Ordenação de Lançamentos (Receitas Primeiro, Valor DESC) ⭐ MVP

**User Story**: As a user reviewing a monthly budget, I want the API and transactions list to return and display incomes first and expenses next, both ordered from highest to lowest amount, so that I can immediately spot my largest inflows and outflows.

**Why P1**: Entrega diretamente a mudança de regra de negócio e contrato HTTP pedida pelo usuário.

**Acceptance Criteria** (each line is one EARS pattern):

1. (`UXM-01`) WHEN a client sends `GET /api/v1/budgets/{budgetId}/transactions` THEN the backend SHALL return HTTP `200` with JSON `{ "incomes": [...], "expenses": [...] }` where `incomes` contains only `INCOME` transactions and `expenses` contains only `EXPENSE` transactions, each list ordered by `amount DESC, due_date ASC NULLS LAST, created_at ASC`.
2. (`UXM-02`) WHEN query filters (`type`, `status`, `categoryId`, `beneficiaryId`, `originId`, `search`) are supplied to `GET /api/v1/budgets/{budgetId}/transactions` THEN the backend SHALL apply all filters before partitioning into `incomes` and `expenses`, returning `[]` for any group excluded by the filters (including `expenses: []` for `type=INCOME` and `incomes: []` for `type=EXPENSE`).
3. (`UXM-03`) WHEN `/budgets/:id` renders transactions on desktop (`>= 1024px`) or mobile (`< 1024px`) THEN the frontend SHALL display all `incomes` followed immediately by all `expenses` in a single continuous list without section headers between them, preserving the backend's `amount DESC` order.
4. (`UXM-04`) IF a client requests `GET /api/v1/budgets/{budgetId}/transactions` for a non-existent `budgetId` or without valid authentication THEN the backend SHALL return RFC 9457 `application/problem+json` error responses (`404` and `401` respectively) while keeping `io.github.tiaggofg.lumo.domain..` free of framework imports (`AD-003`).

**Independent Test**: Criar um orçamento com receitas e despesas fora de ordem de valor via API/Testcontainers, chamar `GET /api/v1/budgets/{id}/transactions` com e sem filtros verificando o JSON `{ incomes, expenses }` ordenado por `amount DESC`, e validar via Playwright que a lista contínua em `/budgets/:id` exibe receitas no topo e despesas abaixo sem cabeçalhos de seção.

---

### P1: KPI Consolidado e Filtros Recolhíveis no Mobile na Tela de Lançamentos ⭐ MVP

**User Story**: As a mobile user managing transactions, I want compact consolidated KPIs and collapsible advanced filters so that I can see actual transactions immediately above the fold without scrolling past tall cards and filter rows.

**Why P1**: Resolve a dor principal de usabilidade mobile relatada na tela de lançamentos.

**Acceptance Criteria** (each line is one EARS pattern):

1. (`UXM-05`) WHILE viewport width is `< 768px` and budget detail is loaded, `/budgets/:id` SHALL render a single rounded KPI card divided internally into a 2×2 Cartesian grid (`data-testid="budget-summary-mobile-grid"`) with 4 quadrants (`Receitas`, `Despesas`, `Saldo` with info tooltip, and `Quitação` with `% pago` progress bar and settled/open counts), with total card height `<= 210px` at a `390px` viewport width.
2. (`UXM-06`) WHILE viewport width is `>= 768px`, `/budgets/:id` SHALL render a more compact 3-column KPI cards layout (`Receitas`, `Despesas`, `Saldo do Mês`) with reduced padding/typography (`p-4`, `text-2xl`), all planned and realized values, info tooltips, and the expense payment progress indicator.
3. (`UXM-07`) WHILE viewport width is `< 1024px`, the `/budgets/:id` filter bar SHALL keep the type tabs (`Todas`, `Receitas`, `Despesas`) and search input visible while collapsing advanced filter controls (`Status`, `Categoria`, `Beneficiário`, conditional `Origem`, and `Limpar filtros`) by default behind a `"Filtros"` toggle button with `aria-expanded="false"`.
4. (`UXM-08`) WHEN a user clicks the `"Filtros"` toggle button on `< 1024px` THEN `/budgets/:id` SHALL toggle visibility of the advanced filter panel updating `aria-expanded`, and SHALL display a numeric badge on the `"Filtros"` button whenever 1 or more advanced filters (`status`, `categoryId`, `beneficiaryId`, `originId`) are active.
5. (`UXM-09`) WHILE viewport width is `>= 1024px`, the `/budgets/:id` filter bar SHALL display all filter controls expanded inline without requiring a toggle click.

**Independent Test**: Abrir `/budgets/:id` em viewport `390x844` via Playwright, medir a altura do card consolidado (`<= 210px`), confirmar que os filtros avançados iniciam recolhidos, abrir o painel via `"Filtros"`, aplicar filtros e confirmar o contador no botão; em `1280x800`, confirmar os 3 cards de KPI e filtros inline.

---

### P1: Skeleton de Cold Start (Neon Idle) e Primitivo Reutilizável `<z-skeleton>` ⭐ MVP

**User Story**: As a user opening Lumo after the serverless Neon database went idle, I want to see an immediate App Shell skeleton (and a subtle connection notice if startup takes over 2 seconds) instead of a blank screen so that I know the application is loading.

**Why P1**: Elimina a percepção de tela travada/vazia na primeira requisição após o *auto-suspend* do Neon.

**Acceptance Criteria** (each line is one EARS pattern):

1. (`UXM-10`) The frontend SHALL provide a reusable ZardUI component `<z-skeleton>` in `frontend/src/app/shared/ui/skeleton/` exported from `shared/ui/index.ts`, styled for Light and Dark modes with `aria-hidden="true"` and `motion-reduce:animate-none`.
2. (`UXM-11`) WHILE `AuthService.status()` is `'loading'` during initial app bootstrap (`GET /api/v1/auth/me`) before route guards resolve, the root application SHALL render an App Shell skeleton (mobile dark top bar or desktop dark sidebar rail plus content skeleton, or a centered login-card skeleton when the initial path is `/login`) instead of an empty background.
3. (`UXM-12`) WHILE `AuthService.status()` remains `'loading'` for more than `2000ms` during initial bootstrap, the boot skeleton SHALL display a discrete status message `"Conectando ao servidor..."` with `role="status"` and `aria-live="polite"`, and SHALL clear the timer when loading completes or the component is destroyed.

**Independent Test**: Interceptar `GET /api/v1/auth/me` no Playwright (ou testes unitários com timer falso) com atraso de `2500ms`, verificando renderização imediata do skeleton do App Shell (e do card de login em `/login`), exibição de `"Conectando ao servidor..."` após `2000ms` e transição limpa ao resolver.

---

### P2: Skeletons Estruturais em Todas as Páginas Autenticadas

**User Story**: As a user navigating between Lumo pages while API requests run, I want each page to render layout-matched structural skeletons so that I never see blank areas, misleading empty states, or stale data from another selection.

**Why P2**: Completa a experiência consistente de carregamento após o bootstrap inicial em todas as rotas.

**Acceptance Criteria** (each line is one EARS pattern):

1. (`UXM-13`) WHILE `/dashboard` is loading budgets or the selected budget detail (`loadingList()` or `loadingDetail()` without matching detail), the page SHALL render header-control skeletons, 4 KPI card skeletons, and 4 chart container skeletons instead of blank content or stale data from another month.
2. (`UXM-14`) WHILE `/budgets/:id` is loading initial budget detail or switching to a different `:id` (`detail()?.id !== id()`), the page SHALL render title, KPI (consolidated card on `< md` or 3 cards on `md+`), and transaction list skeletons without displaying `"Nenhum lançamento encontrado"` or stale data from a previous budget; WHILE only filtered transactions are reloading (`loadingTransactions()`), the page SHALL render skeleton rows/cards in the transactions area while keeping KPIs and filters stable.
3. (`UXM-15`) WHILE `/budgets`, `/recurrences`, or `/catalog` is loading its data on initial load (or during filter reload on `/recurrences`), each page SHALL render structured card skeletons matching its layout instead of empty states (`"Nenhuma recorrência cadastrada ainda."`, empty catalog grids, or blank unformatted boxes).
4. (`UXM-16`) IF any API request fails (network error, timeout, `4xx`, or `5xx`) while a boot or page skeleton is displayed THEN the application SHALL clear the loading state so the UI never remains stuck on a skeleton, redirecting to `/login` on unauthenticated boot or showing the error toast via `problemDetailInterceptor`.

**Independent Test**: Simular latência nas rotas `/api/v1/budgets`, `/api/v1/budgets/:id`, `/api/v1/budgets/:id/transactions`, `/api/v1/recurring-transactions`, `/api/v1/categories` e `/api/v1/beneficiaries` no Playwright (incluindo cenário de erro `500`), verificando os skeletons em cada rota e a liberação do estado de loading após resposta ou falha.

---

## Edge Cases

- IF `GET /api/v1/auth/me` fails due to network error, timeout, or HTTP `401`/`5xx` while the boot skeleton is shown THEN `AuthService` SHALL transition out of `'loading'` so the boot skeleton disappears and the router redirects to `/login` without hanging.
- IF a user triggers rapid filter changes or switches `/budgets/:id` before an earlier HTTP request completes THEN the store SHALL ignore stale out-of-order responses using a request sequence guard so only the latest request updates transactions and clears `loadingTransactions()`.
- WHEN the user switches from `Todas` or `Receitas` to `Despesas` while an `originId` filter is active THEN the page SHALL clear `originId` and decrement the mobile `"Filtros"` active count badge immediately.
- IF currency totals exceed `R$ 100.000,00` in the mobile consolidated 2-column KPI card THEN Receitas and Despesas columns SHALL wrap or scale cleanly (`min-w-0`, responsive typography) without causing horizontal overflow at `390px`.
- WHERE the user enables `prefers-reduced-motion: reduce`, `<z-skeleton>` SHALL disable pulse animation while keeping visible placeholder surfaces.

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| UXM-01 | P1: Contrato Agrupado e Ordenação de Lançamentos | Phase 1 (T1, T2, T3, T4), Phase 3 (T10), Phase 4 (T17, T18) | Verified |
| UXM-02 | P1: Contrato Agrupado e Ordenação de Lançamentos | Phase 1 (T1, T2, T3, T4), Phase 4 (T17, T18) | Verified |
| UXM-03 | P1: Contrato Agrupado e Ordenação de Lançamentos | Phase 3 (T10, T11, T12), Phase 4 (T17) | Verified |
| UXM-04 | P1: Contrato Agrupado e Ordenação de Lançamentos | Phase 1 (T1, T3, T4, T5) | Verified |
| UXM-05 | P1: KPI Consolidado e Filtros Recolhíveis no Mobile | Phase 3 (T12), Phase 4 (T17) | Verified |
| UXM-06 | P1: KPI Consolidado e Filtros Recolhíveis no Mobile | Phase 3 (T12), Phase 4 (T17) | Verified |
| UXM-07 | P1: KPI Consolidado e Filtros Recolhíveis no Mobile | Phase 3 (T12), Phase 4 (T17) | Verified |
| UXM-08 | P1: KPI Consolidado e Filtros Recolhíveis no Mobile | Phase 3 (T12), Phase 4 (T17) | Verified |
| UXM-09 | P1: KPI Consolidado e Filtros Recolhíveis no Mobile | Phase 3 (T12), Phase 4 (T17) | Verified |
| UXM-10 | P1: Skeleton de Cold Start e `<z-skeleton>` | Phase 2 (T6, T7) | Verified |
| UXM-11 | P1: Skeleton de Cold Start e `<z-skeleton>` | Phase 2 (T8, T9), Phase 4 (T17) | Verified |
| UXM-12 | P1: Skeleton de Cold Start e `<z-skeleton>` | Phase 2 (T8, T9), Phase 4 (T17) | Verified |
| UXM-13 | P2: Skeletons Estruturais em Todas as Páginas | Phase 4 (T13, T17) | Verified |
| UXM-14 | P2: Skeletons Estruturais em Todas as Páginas | Phase 3 (T11, T12), Phase 4 (T17) | Verified |
| UXM-15 | P2: Skeletons Estruturais em Todas as Páginas | Phase 4 (T14, T15, T16, T17) | Verified |
| UXM-16 | P2: Skeletons Estruturais em Todas as Páginas | Phase 2 (T8, T9), Phase 3 (T11, T12), Phase 4 (T13, T14, T15, T16, T17) | Verified |

**Coverage:** 16 total, 16 mapped to tasks, 0 unmapped

---

## Sources

- Solicitação do usuário em 2026-12-29 + respostas de decisão em `.specs/features/13-mobile-ux-transactions-skeletons/context.md`.
- `frontend/src/app/features/budgets/budget-detail-page.component.ts` e `budgets-store.service.ts` — estrutura atual de KPIs, filtros e consumo de transações.
- `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/BudgetTransactionResource.java` e `TransactionQueryAdapter.java` — contrato HTTP e ordenação SQL atual.
- `frontend/src/app/core/auth/auth.guard.ts`, `auth.service.ts` e `frontend/src/app/app.ts` — bloqueio de rota durante `GET /api/v1/auth/me`.
- `frontend/src/app/features/dashboard/dashboard-page.component.ts`, `budget-list-page.component.ts`, `recurrences-page.component.ts` e `catalog-page.component.ts` — telas autenticadas atuais.
- `.specs/STATE.md` (`AD-003`, `AD-005`, `AD-007`, `AD-010`, `AD-011`, `AD-014`) — invariantes arquiteturais ativas.

---

## Success Criteria

- [x] `GET /api/v1/budgets/{budgetId}/transactions` retorna `{ "incomes": [...], "expenses": [...] }` ordenado por `amount DESC, due_date ASC NULLS LAST, created_at ASC`, preservando todos os filtros e erros RFC 9457.
- [x] Em `/budgets/:id` no mobile (`390x844`), o card único com grade 2×2 cartesiana de KPIs mede `<= 210px` de altura (com 3 cards compactos em `>= 768px`), os filtros avançados iniciam recolhidos atrás de `"Filtros"` com contador preciso, e a lista exibe receitas antes de despesas com cabeçalhos divisórios na aba `Todas`.
- [x] Durante o atraso de `GET /api/v1/auth/me`, a aplicação exibe skeleton imediato do App Shell (ou card de login em `/login`) e mostra `"Conectando ao servidor..."` após `2000ms`.
- [x] Todas as páginas (`/dashboard`, `/budgets`, `/budgets/:id`, `/recurrences`, `/catalog`) exibem skeletons estruturais durante carregamento sem flash de estados vazios ou dados obsoletos, liberando o loading em caso de erro.
- [x] Suítes backend (`./mvnw verify`), frontend (lint, build, unit, Playwright desktop e mobile) e `quality-check.sh` passam sem regressões.

---

## Refinamentos Pós-Revisão Crítica de UI (2026-12-29)

- Tabela desktop de `/budgets/:id` compactada para eliminar overflow horizontal em `1440×900` com sidebar aberta, mantendo as 8 colunas separadas (`AD-014`).
- Quadrante `QUITAÇÃO` no mobile unificado em **Sky** com rodapé semanticamente consistente (`Restante R$ ...` das despesas previstas − pagas), evitando mistura de bases (`AD-005`) e removendo `font-mono` de prosa.
- Cards mobile passam a exibir vencimento (`dd/MM`), observações truncadas em 1 linha, dot colorido na categoria, chip compacto de beneficiário e badge de status com affordance interativa (`[interactive]="true"`).
- Topbar mobile exibe seletor de tema e avatar à direita (`position="below-right"`), liberando o drawer apenas para navegação; link `← ORÇAMENTOS` movido para o topo esquerdo acima do título; espaçamento mobile reduzido para antecipar o 1º lançamento acima da dobra.
- Cabeçalhos agrupados compactos (`Receitas` / `Despesas` com contagem e subtotal) adicionados na aba `Todas` e ocultos nas abas filtradas.
- Grid de filtros desktop proporcional (`minmax(190px,1.5fr) ... auto`) para evitar truncamento do placeholder de busca.
- Melhorias de acessibilidade e Web Interface Guidelines: `touch-action: manipulation`, `focus-visible:ring-2`, alvo ≥ `24×24px` nos botões `ⓘ`, `role="tablist"`/`role="tab"`/`aria-selected`, `aria-label` contextual nos toggles/ações/busca, `autocomplete="off"`, reticências `…` e `transition-[width]`/`transition-shadow`.
