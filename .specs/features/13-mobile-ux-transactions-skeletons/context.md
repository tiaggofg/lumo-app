# Mobile UX, Transactions Ordering & Loading Skeletons Context

**Gathered:** 2026-12-29
**Spec:** `.specs/features/13-mobile-ux-transactions-skeletons/spec.md`
**Status:** Approved

---

## Feature Boundary

Esta feature entrega quatro melhorias coordenadas de UI/UX mobile e feedback de carregamento no Lumo:

1. Card único consolidado de KPIs no mobile (`< md`) na tela de lançamentos (`/budgets/:id`), mantendo os 3 cards no desktop (`>= md`).
2. Evolução do endpoint `GET /api/v1/budgets/{budgetId}/transactions` para retornar `{ "incomes": [...], "expenses": [...] }` (ambos ordenados por valor `DESC`), exibidos em lista única contínua na tela de lançamentos (receitas no topo, despesas logo abaixo, sem cabeçalhos de seção).
3. Primitivo reutilizável ZardUI `<z-skeleton>`, skeleton imediato do App Shell durante o cold start do Neon (`GET /api/v1/auth/me`) com aviso discreto após `2000ms` (`"Conectando ao servidor..."`), e skeletons estruturais nas páginas autenticadas (`/dashboard`, `/budgets`, `/budgets/:id`, `/recurrences`, `/catalog`).
4. Filtros avançados recolhíveis (`Status`, `Categoria`, `Beneficiário`, `Origem` condicional e `Limpar filtros`) atrás de um botão `"Filtros"` com contador no mobile (`< lg`), mantendo abas de tipo e campo de busca visíveis.

---

## Implementation Decisions

### Mobile KPIs na Tela de Lançamentos

- Escolha refinada pelo usuário após teste local (rascunho 2×2 em 2026-12-29):
  - Mobile (`< md`, `< 768px`): **card único** dividido internamente em **grade 2×2 tipo plano cartesiano** com divisores `+` finos (`Receitas`, `Despesas`, `Saldo` com tooltip informativo e `Quitação` com `% pago`, barra de progresso e contagem pagos/abertos), com altura total `<= 210px` em viewport `390px`.
  - Desktop (`>= md`, `>= 768px`): manter os **3 cards lado a lado** (`Receitas`, `Despesas`, `Saldo do Mês`), porém mais compactos e proporcionais (`p-4`, `gap-4`, `text-2xl`).

### Ordenação e Contrato de Lançamentos (Receitas → Despesas, Valor DESC)

- Escolha do usuário: `"Lista única contínua (Receitas no topo e Despesas logo abaixo, sem cabeçalhos de seção)"`.
- O endpoint `GET /api/v1/budgets/{budgetId}/transactions` passa a retornar `{ "incomes": [...], "expenses": [...] }`, ambos ordenados por `amount DESC`, preservando todos os filtros atuais (`type`, `status`, `categoryId`, `beneficiaryId`, `originId`, `search`).
- No frontend (`/budgets/:id`), tanto a tabela desktop quanto os cards mobile continuam em uma única lista contínua sem cabeçalhos de seção: todas as receitas aparecem primeiro e as despesas logo em seguida.

### Skeletons de Carregamento e Cold Start do Neon

- Escolha do usuário: `"(Recommended) Skeleton do App Shell (barra superior/sidebar + skeleton de conteúdo) com aviso discreto se demorar > 2s (ex.: \"Conectando ao servidor...\")"`.
- Criar o primitivo ZardUI `<z-skeleton>` em `frontend/src/app/shared/ui/skeleton/` (exportado em `shared/ui/index.ts`) com suporte a Light/Dark Mode, `aria-hidden="true"` e `motion-reduce:animate-none`.
- Enquanto `AuthService.status() === 'loading'` (antes de `authGuard` / `guestGuard` resolverem `GET /api/v1/auth/me`), exibir imediatamente um skeleton de App Shell (barra superior dark no mobile / sidebar dark no desktop + placeholders de conteúdo).
- Se o carregamento inicial de sessão permanecer pendente por mais de `2000ms`, exibir o aviso discreto `"Conectando ao servidor..."` (`role="status"`, `aria-live="polite"`), cancelando o timer ao concluir ou destruir o componente.
- Adicionar skeletons estruturais compatíveis com o layout real em `/dashboard`, `/budgets`, `/budgets/:id`, `/recurrences` e `/catalog`.

### Filtros Recolhíveis no Mobile

- Escolha do usuário: `"(Recommended) Recolher os selects (Status, Categoria, Beneficiário, Origem) em um botão \"Filtros\" com contador no mobile, mantendo abas e busca visíveis"`.
- Em `< lg` (`< 1024px`), as abas de tipo e o campo de busca permanecem visíveis; os selects avançados e `"Limpar filtros"` iniciam recolhidos atrás de um botão `"Filtros"` (`aria-expanded`) com badge numérico quando houver `>= 1` filtro avançado ativo (`status`, `categoryId`, `beneficiaryId`, `originId`).
- Em `>= lg` (`>= 1024px`), todos os controles permanecem expandidos inline como hoje.

### Agent's Discretion

- Critério de desempate determinístico na ordenação SQL: `due_date ASC NULLS LAST, created_at ASC` após `amount DESC`.
- Ordem das abas de tipo alinhada à nova ordem da listagem: `Todas`, `Receitas`, `Despesas`.
- Quando a rota inicial durante o cold start for `/login`, renderizar skeleton centralizado no formato do card de login (sem sidebar autenticada).
- Tons exatos de Tailwind para o `<z-skeleton>` no Light e Dark Mode (ex.: `bg-slate-200/80 dark:bg-slate-800/80`).

### Declined / Undiscussed Gray Areas → Assumptions

- Nenhuma área foi recusada pelo usuário; todas as 4 decisões de produto foram confirmadas explicitamente.

---

## Specific References

- `frontend/src/app/features/budgets/budget-detail-page.component.ts` — KPIs atuais, abas, filtros e listagens desktop/mobile.
- `frontend/src/app/features/budgets/budgets-store.service.ts` — consumo de `/api/v1/budgets/:id/transactions` e sinais de loading.
- `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/BudgetTransactionResource.java` — contrato atual de listagem.
- `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/transaction/TransactionQueryAdapter.java` — query SQL nativa e ordenação atual.
- `frontend/src/app/core/auth/auth.guard.ts` e `frontend/src/app/app.ts` — ponto de espera do `GET /api/v1/auth/me` durante cold start do Neon.
- `frontend/src/app/features/dashboard/dashboard-page.component.ts`, `budget-list-page.component.ts`, `recurrences-page.component.ts` e `catalog-page.component.ts` — telas que receberão skeletons estruturais.

---

## Deferred Ideas

None - discussion stayed within feature scope.
