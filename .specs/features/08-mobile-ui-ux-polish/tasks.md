# 08 — Mobile UI/UX Polish Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, the walk, check_proofs, the Verifier and the screens sub-agent).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

---

**Spec**: `.specs/features/08-mobile-ui-ux-polish/spec.md`
**Design**: skipped (scope Medium — refinamentos de frontend em componentes Angular/ZardUI existentes, `ThemeService`, shell e páginas, sem novos padrões arquiteturais nem alterações de backend)
**Status**: Completed
**Build**: `cd frontend && npm run lint; cd frontend && npm run build; cd frontend && npm test -- --watch=false`
**Run unit**: `cd frontend && npm test -- --watch=false`

---

## Test Coverage Matrix

> Generated from codebase, project guidelines, and spec - confirm before Execute. Guidelines found: `AGENTS.md`, `frontend/package.json`, `frontend/angular.json`, `frontend/src/app/core/services/theme.service.spec.ts`, `frontend/src/app/core/layout/app-shell.component.spec.ts`, `frontend/src/app/shared/ui/select/z-select.component.spec.ts`, `frontend/src/app/shared/ui/dialog/z-dialog.component.spec.ts`, `frontend/src/app/features/dashboard/dashboard-page.component.spec.ts`, `frontend/src/app/features/budgets/budget-detail-page.component.spec.ts`, `frontend/src/app/features/auth/login-page.component.spec.ts`, `frontend/e2e/lumo-mvp.spec.ts`.

| Code Layer | Required Test Type | Coverage Expectation | Location Pattern | Run Command |
| --- | --- | --- | --- | --- |
| Core Services (`core/services/`) | unit | 1:1 para todos os modos de `ThemeService` (`system`, `light`, `dark`), persistência/restauração em `localStorage`, reação a `matchMedia` `change`, sincronização `storage` entre abas e fallbacks de erro | `frontend/src/app/core/services/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Layout Components (`core/layout/`) | unit | 1:1 para `ThemeSelectorComponent` (opções, checkmark, fechar com clique fora/`Escape`), `AppFooterComponent` e integração sem sobreposição de popovers em `AppShellComponent` | `frontend/src/app/core/layout/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Shared UI Primitives (`shared/ui/`) | unit | 1:1 para ausência de auto-focus em `ZSelectComponent`, toggle touch/clamping/dismiss em `ZTooltipDirective`, bottom-sheet mobile e footer lado a lado em `ZDialogComponent` e `ZConfirmDialogComponent` | `frontend/src/app/shared/ui/**/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Feature Pages (`features/`) | unit | 1:1 para título e controles mobile do Dashboard, botão voltar à direita + filtros 2 colunas no Orçamento Mensal, rótulos KPI sem parênteses + `Previsto`/tooltip em ambas as telas e tema/rodapé no Login | `frontend/src/app/features/**/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Entry HTML (`index.html`) | none | - (build gate + verificação E2E real) | `frontend/src/index.html` | build gate only |
| Frontend E2E (`e2e/`) | e2e | Desktop (`1440x900`) e Mobile (`375x812`): cabeçalhos desempilhados, botão voltar à direita no mobile, select sem auto-focus, KPIs com tooltip tocável dentro da viewport, modal bottom-sheet com rodapé lado a lado, tema `system`/`light`/`dark` persistido após reload e rodapé visível | `frontend/e2e/*.spec.ts` | `cd frontend && npx playwright test --reporter=list` |

## Gate Check Commands

> Generated from codebase - confirm before Execute.

| Gate Level | When to Use | Command |
| --- | --- | --- |
| Quick | After tasks with unit tests only | `cd frontend && npm test -- --watch=false` |
| Full | After tasks with e2e tests | `cd frontend && npm test -- --watch=false && npx playwright test --reporter=list` |
| Build | After phase completion or HTML/config-only tasks | `cd frontend && npm run lint && npm run build && npm test -- --watch=false` |

---

## Execution Plan

Phases are ordered and run sequentially - each phase completes before the next begins, and tasks within a phase execute in order.

### Phase 1: Theme Engine, Footer, Select & Tooltip Primitives

```
T1 → T2 → T3 → T4 → T5 → T6
```

### Phase 2: Mobile Modals, Shell/Login, Dashboard, Budget Detail & E2E

```
T7 → T8 → T9 → T10 → T11 → T12 → T13
```

---

## Task Breakdown

### T1: Upgrade `ThemeService` to support `system`, `light`, and `dark` with browser persistence

**What**: Refatorar `ThemeService` para introduzir o tipo `ThemePreference = 'system' | 'light' | 'dark'`, expor o signal `preference` (padrão `'system'` quando `lumo-theme` estiver ausente ou inválido em `localStorage`), manter `isDark` derivado do modo escolhido + `window.matchMedia('(prefers-color-scheme: dark)')`, persistir a escolha exata (`'system'`, `'light'` ou `'dark'`) em `localStorage` (`lumo-theme`) em `setPreference(mode)` (preservando `setDark(dark)` e `toggle()` compatíveis), escutar alterações em tempo real de `matchMedia` (`change`) enquanto `preference() === 'system'`, sincronizar alterações vindas de outras abas via evento `window` `storage`, e tratar com segurança ambientes sem `matchMedia` ou `localStorage`, atualizando os testes unitários em `theme.service.spec.ts`.
**Where**: `frontend/src/app/core/services/theme.service.ts`
**Depends on**: None
**Reuses**: `frontend/src/app/core/services/theme.service.ts`, `frontend/src/app/core/services/theme.service.spec.ts`, Angular Signals (`signal`, `inject`, `DOCUMENT`)
**Requirement**: THEME-01, THEME-02

**Done when**:

- [x] `ThemeService` exporta `ThemePreference = 'system' | 'light' | 'dark'`, expõe `readonly preference` e `readonly isDark`, e oferece `setPreference(mode: ThemePreference)`.
- [x] Quando `localStorage` não tem `lumo-theme` ou contém valor inválido, inicia com `preference() === 'system'` e resolve `isDark()` via `matchMedia('(prefers-color-scheme: dark)')`.
- [x] `setPreference('system' | 'light' | 'dark')` grava o valor exato em `localStorage.setItem('lumo-theme', mode)`, sincroniza `<html class="dark">` e restaura exatamente o modo salvo em novas instâncias/reloads.
- [x] Enquanto `preference() === 'system'`, eventos `change` de `matchMedia` atualizam `isDark()` e `<html class="dark">` imediatamente; nos modos `'light'` e `'dark'`, mudanças do SO são ignoradas.
- [x] Evento `storage` em `window` para a chave `lumo-theme` sincroniza `preference()` e `isDark()` entre abas; ausência/erro de `matchMedia` ou `localStorage` faz fallback seguro para Light sem lançar exceção.
- [x] Testes unitários em `frontend/src/app/core/services/theme.service.spec.ts` cobrem todos os modos, persistência/restauração, reação a `matchMedia`, sync cross-tab e fallback de erro.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 8 tests pass in `theme.service.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(theme): support system theme with browser persistence`

---

### T2: Add anti-FOUC inline theme bootstrap script in `index.html`

**What**: Adicionar um script inline enxuto no `<head>` de `frontend/src/index.html` que lê `localStorage.getItem('lumo-theme')` (com fallback seguro para `matchMedia('(prefers-color-scheme: dark)').matches` quando ausente ou `'system'`) e aplica/remove a classe `dark` em `document.documentElement` antes do bootstrap do Angular para evitar flash de tema incorreto.
**Where**: `frontend/src/index.html`
**Depends on**: T1
**Reuses**: Chave `lumo-theme` e convenção `document.documentElement.classList` de `ThemeService`
**Requirement**: THEME-02

**Done when**:

- [x] `frontend/src/index.html` contém script inline envolvido em `try/catch` que lê `localStorage.getItem('lumo-theme')`, resolve `'dark'`, `'light'` ou `'system'`/`null` via `prefers-color-scheme: dark`, e aplica/remove `dark` em `<html>`.
- [x] Gate check passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false`

**Tests**: none
**Gate**: build
**Commit**: `feat(theme): apply saved or system theme before bootstrap`

---

### T3: Create reusable `ThemeSelectorComponent` popover (`Sistema`, `Claro`, `Escuro`)

**What**: Criar o componente standalone `ThemeSelectorComponent` (`<app-theme-selector>`) com botão gatilho que exibe ícone coerente com a preferência ativa (`pi-desktop` para `Sistema`, `pi-sun` para `Claro`, `pi-moon` para `Escuro`), suporte a variações de superfície (`dark-surface` para sidebar/drawer e `adaptive` para login) e posicionamento de popover (`above`, `right`, `below-right`), abertura de menu compacto `[data-testid="theme-selector-menu"]` listando `Sistema`, `Claro` e `Escuro` com ícones e checkmark na opção ativa, persistência via `ThemeService.setPreference(...)`, fechamento automático ao selecionar, clicar fora ou pressionar `Escape`, e evento `(menuOpened)` para coordenação com outros popovers, com testes unitários co-localizados em `theme-selector.component.spec.ts`.
**Where**: `frontend/src/app/core/layout/theme-selector.component.ts`
**Depends on**: T2
**Reuses**: `ThemeService`, `ZTooltipDirective`, padrões de popover de `UserProfilePopoverComponent`
**Requirement**: THEME-03

**Done when**:

- [x] `ThemeSelectorComponent` renderiza botão gatilho com `aria-haspopup="menu"`, `aria-expanded` e `data-testid` configurável (`buttonTestId`), exibindo ícone da preferência ativa (`system`/`light`/`dark`).
- [x] Clicar no gatilho abre `[data-testid="theme-selector-menu"]` com as 3 opções (`Sistema`, `Claro`, `Escuro`), destacando a opção ativa com checkmark (`data-testid="theme-option-<mode>"` e `aria-checked="true"`).
- [x] Selecionar uma opção chama `ThemeService.setPreference(mode)` e fecha o popover; clicar fora ou pressionar `Escape` fecha o popover sem alterar o tema.
- [x] Suporta fechamento programático (método `closeMenu()` ou input/coordenação) e emite `opened` ao abrir para evitar sobreposição com o popover de perfil.
- [x] Testes unitários em `frontend/src/app/core/layout/theme-selector.component.spec.ts` cobrem abertura, exibição das 3 opções com checkmark, seleção/persistência, clique fora e `Escape`.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 6 tests pass in `theme-selector.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(theme): add theme selector popover component`

---

### T4: Create reusable `AppFooterComponent` (`© 2026 Lumo · Made by Tiago Godoy`)

**What**: Criar o componente standalone `AppFooterComponent` (`<app-footer>`) que renderiza um `<footer>` discreto, responsivo e acessível com `data-testid="app-footer"` exibindo `© 2026 Lumo · Made by Tiago Godoy`, adaptado aos temas Light e Dark, com testes unitários co-localizados em `app-footer.component.spec.ts`.
**Where**: `frontend/src/app/core/layout/app-footer.component.ts`
**Depends on**: T3
**Reuses**: Tokens Tailwind CSS v4 de superfícies e tipografia do Lumo (`slate-500`/`slate-400`, `border-slate-200/70 dark:border-slate-800/80`)
**Requirement**: FOOTER-01

**Done when**:

- [x] `AppFooterComponent` renderiza elemento semântico `<footer>` com `data-testid="app-footer"` contendo exatamente `© 2026 Lumo · Made by Tiago Godoy`.
- [x] Estilização discreta se adapta a Light Mode e Dark Mode sem causar overflow horizontal em `375px`.
- [x] Testes unitários em `frontend/src/app/core/layout/app-footer.component.spec.ts` validam a renderização do `<footer>` e do texto exato.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 2 tests pass in `app-footer.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(layout): add product footer component`

---

### T5: Prevent auto-focus on `ZSelectComponent` search input when opening dropdown

**What**: Remover o `.focus()` automático sobre `searchInput` dentro do `effect()` de abertura em `ZSelectComponent` para impedir a abertura forçada do teclado virtual no mobile ao abrir qualquer select pesquisável, mantendo o foco manual quando o usuário clica/toca explicitamente no input de busca ou aciona `clearSearch`, atualizando `z-select.component.spec.ts`.
**Where**: `frontend/src/app/shared/ui/select/z-select.component.ts`
**Depends on**: T4
**Reuses**: `frontend/src/app/shared/ui/select/z-select.component.ts`, `frontend/src/app/shared/ui/select/z-select.component.spec.ts`
**Requirement**: SELECT-01

**Done when**:

- [x] Ao abrir `<z-select [searchable]="true">`, `document.activeElement` NÃO é movido automaticamente para `[data-testid="z-select-search"]`.
- [x] Ao clicar/focar explicitamente em `[data-testid="z-select-search"]` e digitar, a filtragem case-insensitive e sem acentos continua funcionando normalmente.
- [x] `z-select.component.spec.ts` testa explicitamente que abrir o select pesquisável não foca `z-select-search` e que interação direta no input filtra normalmente.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 11 tests pass in `z-select.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `fix(ui): prevent z-select from auto-focusing search input`

---

### T6: Enhance `ZTooltipDirective` with touch/click toggle, dismiss listeners, and viewport clamping

**What**: Aprimorar `ZTooltipDirective` para suportar alternância de visibilidade por clique/toque (além de `mouseenter`/`focusin`), fechamento ao clicar fora do elemento host, pressionar `Escape` ou rolar a página, quebra de linha (`max-w-[260px] whitespace-normal`) e clamping horizontal/vertical seguro dentro da viewport (`>= 8px` das bordas esquerda/direita), garantindo leitura confortável em viewports mobile `375px`, com testes unitários co-localizados em `z-tooltip.directive.spec.ts`.
**Where**: `frontend/src/app/shared/ui/tooltip/z-tooltip.directive.ts`
**Depends on**: T5
**Reuses**: `frontend/src/app/shared/ui/tooltip/z-tooltip.directive.ts`
**Requirement**: KPI-03

**Done when**:

- [x] Hover (`mouseenter`) e foco (`focusin`) continuam exibindo `[data-testid="z-tooltip-popover"]`, e `mouseleave`/`focusout` ocultam quando não fixado por clique.
- [x] Clicar/tocar no elemento com `zTooltip` abre o tooltip e clicar novamente fecha; enquanto aberto por clique, clicar fora, pressionar `Escape` ou disparar `scroll` fecha o popover.
- [x] O popover usa `max-w-[260px]` com texto quebrável (`whitespace-normal`) e posicionamento clamped entre `8px` e `window.innerWidth - tipWidth - 8` (nunca ultrapassando as bordas em `375px`).
- [x] Testes unitários em `frontend/src/app/shared/ui/tooltip/z-tooltip.directive.spec.ts` cobrem hover/focus, toggle por clique, fechamento por clique fora/`Escape`/scroll e clamping horizontal na borda direita.
- [x] Gate check passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false`
- [x] Test count: >= 6 tests pass in `z-tooltip.directive.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: build
**Commit**: `feat(ui): support touch toggle and clamping in z-tooltip`

---

### T7: Refine `ZDialogComponent` for mobile bottom-sheet layout and side-by-side footer buttons

**What**: Atualizar `ZDialogComponent` para ancorar o diálogo como bottom-sheet em telas mobile (`< 640px`: `items-end p-0 sm:items-center sm:p-4`, painel `rounded-t-2xl sm:rounded-2xl max-h-[90dvh] sm:max-h-[92dvh]`, indicador visual sutil de alça no topo visível apenas em `< sm`, padding confortável com `safe-area-inset-bottom`), e estilizar o container de rodapé para que qualquer par de botões de ação fique automaticamente lado a lado com largura igual no mobile (`grid-cols-2`) e alinhado à direita no desktop (`sm:flex sm:justify-end`), preservando `Escape` coordenado com `<z-select>`, atualizando `z-dialog.component.spec.ts`.
**Where**: `frontend/src/app/shared/ui/dialog/z-dialog.component.ts`
**Depends on**: None
**Reuses**: `frontend/src/app/shared/ui/dialog/z-dialog.component.ts`, `frontend/src/app/shared/ui/dialog/z-dialog.component.spec.ts`
**Requirement**: MODAL-01, MODAL-02

**Done when**:

- [x] Overlay `[data-testid="z-dialog-overlay"]` aplica alinhamento bottom-sheet no mobile (`items-end p-0 sm:items-center sm:p-4`) e o painel usa `rounded-t-2xl sm:rounded-2xl max-h-[90dvh] sm:max-h-[92dvh]`.
- [x] Alça visual sutil (`data-testid="z-dialog-handle"`) é renderizada no topo do diálogo apenas em `< sm` (`sm:hidden`).
- [x] O container de rodapé (`data-testid="z-dialog-footer"`) força disposição lado a lado em 2 colunas (`grid-cols-2`) com botões `w-full` abaixo de `640px` e layout inline à direita em `>= 640px`.
- [x] Fechamento por backdrop, botão `X` e `Escape` (respeitando `<z-select>` interno aberto) permanece íntegro.
- [x] Testes unitários em `frontend/src/app/shared/ui/dialog/z-dialog.component.spec.ts` validam classes de bottom-sheet, handle mobile, container de rodapé mobile e preservação do comportamento de `Escape`.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: all existing + >= 2 new tests pass in `z-dialog.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(ui): adapt z-dialog to mobile bottom-sheet layout`

---

### T8: Refine `ZConfirmDialogComponent` for mobile bottom-sheet layout and side-by-side actions

**What**: Atualizar `ZConfirmDialogComponent` para acompanhar a ergonomia mobile de `ZDialogComponent` (alinhamento bottom-sheet em `< 640px` com `rounded-t-2xl sm:rounded-2xl`, padding seguro e botões `Cancelar` / ação lado a lado em `grid-cols-2` com `styleClass="w-full sm:w-auto"` e `sm:flex sm:justify-end`), criando testes unitários co-localizados em `z-confirm-dialog.component.spec.ts`.
**Where**: `frontend/src/app/shared/ui/alert-dialog/z-confirm-dialog.component.ts`
**Depends on**: T7
**Reuses**: `ZConfirmService`, `ZButtonComponent`, classes mobile de `ZDialogComponent`
**Requirement**: MODAL-01, MODAL-02

**Done when**:

- [x] `[data-testid="z-confirm-dialog"]` usa alinhamento `items-end p-0 sm:items-center sm:p-4` e painel `rounded-t-2xl sm:rounded-2xl`.
- [x] Container de ações usa `grid grid-cols-2 gap-2.5 sm:flex sm:justify-end` com `z-button` ocupando largura total da coluna no mobile e largura natural no desktop.
- [x] Testes unitários em `frontend/src/app/shared/ui/alert-dialog/z-confirm-dialog.component.spec.ts` cobrem renderização, ações lado a lado, confirmação/rejeição e fechamento por `Escape`.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 4 tests pass in `z-confirm-dialog.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(ui): adapt z-confirm-dialog to mobile bottom-sheet`

---

### T9: Integrate `ThemeSelectorComponent` and `AppFooterComponent` in `AppShellComponent`

**What**: Substituir os botões binários de toggle de tema na sidebar desktop e no drawer mobile de `AppShellComponent` por `<app-theme-selector>` (mantendo `buttonTestId="theme-toggle-desktop"` e `buttonTestId="theme-toggle-mobile"`, posicionamento `right` quando sidebar recolhida e `above` quando expandida/mobile, e coordenação mútua para fechar o popover de perfil ao abrir o popover de tema e vice-versa), além de estruturar a coluna principal como `flex flex-col min-w-0 flex-1` com `<main class="flex-1 ...">` e `<app-footer />` ancorado na base, atualizando `app-shell.component.spec.ts`.
**Where**: `frontend/src/app/core/layout/app-shell.component.ts`
**Depends on**: T8
**Reuses**: `ThemeSelectorComponent`, `AppFooterComponent`, `UserProfilePopoverComponent`, `AppShellComponent`
**Requirement**: THEME-03, FOOTER-01

**Done when**:

- [x] Sidebar desktop (expandida e recolhida) e drawer mobile renderizam `<app-theme-selector>` permitindo escolher `Sistema`, `Claro` ou `Escuro`.
- [x] Abrir o popover de tema fecha o popover de perfil se aberto, e abrir o popover de perfil fecha o popover de tema se aberto (zero sobreposição).
- [x] `<app-footer>` é renderizado ao fim da coluna principal, ancorado na base da viewport em páginas curtas sem sobrepor conteúdo ou barra superior mobile.
- [x] Testes unitários em `frontend/src/app/core/layout/app-shell.component.spec.ts` validam o seletor de tema no desktop/mobile, exclusão mútua dos popovers e presença de `[data-testid="app-footer"]`.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: all existing + >= 3 new tests pass in `app-shell.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(layout): add theme selector and footer to app shell`

---

### T10: Integrate `ThemeSelectorComponent` and `AppFooterComponent` in `LoginPageComponent`

**What**: Substituir o botão binário de tema no topo direito de `LoginPageComponent` por `<app-theme-selector>` (`buttonTestId="theme-toggle-login"`, `tone="adaptive"`, `position="below-right"`) e incluir `<app-footer />` ancorado na base da tela de Login sem interferir na centralização do card de login, atualizando `login-page.component.spec.ts`.
**Where**: `frontend/src/app/features/auth/login-page.component.ts`
**Depends on**: T9
**Reuses**: `ThemeSelectorComponent`, `AppFooterComponent`, `LoginPageComponent`
**Requirement**: THEME-03, FOOTER-01

**Done when**:

- [x] `LoginPageComponent` renderiza `<app-theme-selector buttonTestId="theme-toggle-login" />` no topo direito permitindo escolher `Sistema`, `Claro` ou `Escuro`.
- [x] `LoginPageComponent` renderiza `<app-footer />` (`[data-testid="app-footer"]`) na base da tela com `© 2026 Lumo · Made by Tiago Godoy`.
- [x] Testes unitários em `frontend/src/app/features/auth/login-page.component.spec.ts` validam abertura/seleção do popover de tema e exibição do rodapé.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: all existing + >= 2 new tests pass in `login-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(auth): add theme selector and footer to login page`

---

### T11: Refine `DashboardPageComponent` title, mobile controls, and KPI labels/tooltips

**What**: Atualizar `DashboardPageComponent` para: (1) remover `"Dashboard"` do `<h1>` (`data-testid="dashboard-title"`), exibindo somente `{{ d.competenceMonth | competenceMonth }}` quando carregado e `"Visão Geral"` no fallback sem orçamentos; (2) desempilhar controles no mobile (`< 640px`) colocando o seletor de mês em largura total na linha 1 e os dois links de ação (`dashboard-open-budget-btn` e `dashboard-manage-budgets-link`) lado a lado em `grid-cols-2` na linha 2 com rótulos curtos no mobile (`Lançamentos` / `Orçamentos`) e completos em `>= sm` (`Ver lançamentos do mês` / `Gerenciar Orçamentos`); e (3) nos cards KPI (`Receitas`, `Despesas`, `Saldo`), substituir `Realizado (Recebido)` por `Recebido` e `Realizado (Pago)` por `Pago`, adicionando rótulo discreto `"Previsto"` + botão acessível `(i)` com `zTooltip` explicando que o valor em destaque é previsto e pode sofrer alterações, atualizando `dashboard-page.component.spec.ts`.
**Where**: `frontend/src/app/features/dashboard/dashboard-page.component.ts`
**Depends on**: T10
**Reuses**: `ZTooltipDirective`, `ZSelectComponent`, `DashboardPageComponent`
**Requirement**: DASH-01, DASH-02, KPI-01, KPI-02

**Done when**:

- [x] `[data-testid="dashboard-title"]` exibe apenas mês e ano (ex.: `Novembro 2026`) sem a palavra `"Dashboard"`, e `"Visão Geral"` quando não há orçamentos.
- [x] Controles do cabeçalho usam layout responsivo com seletor de mês em linha própria no mobile (`w-full sm:min-w-52 sm:w-auto`) e os 2 links de ação lado a lado (`grid grid-cols-2 sm:flex`) com rótulos concisos no mobile (`Lançamentos` / `Orçamentos`) e completos em `>= sm`.
- [x] Cards de KPI exibem `Recebido` e `Pago` (zero textos com `(Recebido)` ou `(Pago)`), e os 3 cards monetários (`Receitas`, `Despesas`, `Saldo`) exibem indicador `"Previsto"` + botão `(i)` com `zTooltip` (`data-testid="kpi-planned-info-income|expense|balance"`).
- [x] Testes unitários em `frontend/src/app/features/dashboard/dashboard-page.component.spec.ts` cobrem título sem `"Dashboard"` (com e sem orçamento), classes responsivas dos controles, rótulos `Recebido`/`Pago` sem parênteses e indicador `Previsto` + tooltip nos 3 cards monetários.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: all existing + >= 4 new tests pass in `dashboard-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(dashboard): polish mobile controls, title and KPIs`

---

### T12: Refine `BudgetDetailPageComponent` mobile back button, unstacked controls, filters, and KPIs

**What**: Atualizar `BudgetDetailPageComponent` para: (1) posicionar o botão de voltar (`Voltar para orçamentos`) no lado direito (oposto ao título) no mobile (`< 640px`) e à esquerda do título no desktop (`>= 640px`) via `flex-row-reverse justify-between sm:flex-row sm:justify-start`; (2) desempilhar os botões do cabeçalho (`open-dashboard-charts-btn` e `new-transaction-btn`) em `grid-cols-2` lado a lado no mobile com rótulos concisos (`Gráficos` / `Novo`) e completos em `>= sm` (`Ver Gráficos no Dashboard` / `Novo Lançamento`); (3) organizar a grade de filtros no mobile em 2 colunas (`grid-cols-2`, com `filter-search` ocupando `col-span-2` na linha 1, `Status` + `Categoria` na linha 2, `Beneficiário` + `Limpar filtros` na linha 3); e (4) nos cards KPI (`RECEITAS`, `DESPESAS`, `SALDO DO MÊS`), trocar `Realizado (Recebido)` por `Recebido` e `Realizado (Pago)` por `Pago`, adicionando indicador `"Previsto"` + botão acessível `(i)` com `zTooltip` nos 3 cards, atualizando `budget-detail-page.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/budget-detail-page.component.ts`
**Depends on**: T11
**Reuses**: `ZTooltipDirective`, `ZButtonComponent`, `ZSelectComponent`, `BudgetDetailPageComponent`
**Requirement**: BUDGET-01, BUDGET-02, NAV-01, KPI-01, KPI-02

**Done when**:

- [x] Bloco de título + botão de voltar usa `flex-row-reverse justify-between sm:flex-row sm:justify-start` (`data-testid="budget-back-btn"` à direita no mobile e à esquerda em `>= sm`).
- [x] Container de ações do cabeçalho usa `grid grid-cols-2 gap-2.5 sm:flex sm:items-center sm:gap-3` com rótulos concisos no mobile (`Gráficos` / `Novo`) e completos em `>= sm`.
- [x] Grade de filtros usa `grid grid-cols-2 lg:grid-cols-5 gap-3` com `[data-testid="filter-search"]` em `col-span-2 lg:col-span-1`.
- [x] Cards KPI exibem `Recebido` e `Pago` (zero parênteses) e indicador `"Previsto"` + botão `(i)` com `zTooltip` (`data-testid="budget-kpi-planned-info-income|expense|balance"`), preservando o alinhamento dos footers da feature `06`.
- [x] Testes unitários em `frontend/src/app/features/budgets/budget-detail-page.component.spec.ts` cobrem posição responsiva do botão de voltar, ações lado a lado, grade de filtros 2 colunas, rótulos `Recebido`/`Pago` e tooltips de valor previsto.
- [x] Gate check passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false`
- [x] Test count: all existing + >= 4 new tests pass in `budget-detail-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: build
**Commit**: `feat(budgets): polish mobile header, filters and KPIs`

---

### T13: Add Playwright E2E regression tests for mobile UI/UX polish, modals, system theme, and footer

**What**: Adicionar cenários Playwright E2E em `frontend/e2e/lumo-mvp.spec.ts` (executando em desktop e mobile `375x812`) validando na aplicação real: (a) título do Dashboard sem `"Dashboard"`, controles desempilhados lado a lado no mobile (`y` igual nos 2 botões) e zero overflow horizontal; (b) em `/budgets/:id` no mobile, botão de voltar posicionado à direita do título (`backRect.left > titleRect.left`), botões de cabeçalho lado a lado, filtros em 2 colunas e abertura de `Categoria`/`Beneficiário` sem focar `z-select-search`; (c) KPIs com `Recebido`/`Pago` sem parênteses e abertura por toque do tooltip `Previsto` dentro dos limites horizontais da viewport `375px`; (d) modal `Novo Lançamento` ancorado na base (bottom-sheet) no mobile com botões `Cancelar`/`Salvar` lado a lado; (e) detecção automática de `prefers-color-scheme: dark` no modo `Sistema`, troca no popover para `Claro`/`Escuro`/`Sistema` com persistência em `localStorage` após `page.reload()`; e (f) rodapé `© 2026 Lumo · Made by Tiago Godoy` visível em `/login` e nas telas autenticadas.
**Where**: `frontend/e2e/lumo-mvp.spec.ts`
**Depends on**: T12
**Reuses**: `frontend/e2e/lumo-mvp.spec.ts` (helpers de login dev e navegação)
**Requirement**: DASH-01, DASH-02, BUDGET-01, BUDGET-02, NAV-01, SELECT-01, KPI-01, KPI-02, KPI-03, MODAL-01, MODAL-02, THEME-01, THEME-02, THEME-03, FOOTER-01

**Done when**:

- [x] Cenário E2E mobile (`375x812`) comprova título do Dashboard sem `"Dashboard"`, botões lado a lado, botão voltar à direita no detalhe do orçamento, filtros compactos e ausência de auto-focus ao abrir `<z-select>` pesquisável.
- [x] Cenário E2E comprova KPIs com `Recebido`/`Pago` sem parênteses e tooltip `Previsto` aberto por clique/toque dentro dos limites da viewport `375px`.
- [x] Cenário E2E comprova modal `Novo Lançamento` em layout bottom-sheet no mobile com ações lado a lado e layout centralizado no desktop.
- [x] Cenário E2E comprova detecção de `prefers-color-scheme: dark`, seleção via popover (`Sistema`/`Claro`/`Escuro`) e persistência no browser após reload, além do rodapé `© 2026 Lumo · Made by Tiago Godoy` em `/login` e nas rotas autenticadas.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false && npx playwright test --reporter=list`
- [x] Test count: full Vitest + Playwright desktop & mobile suites pass with 0 failures

**Tests**: e2e
**Gate**: full
**Commit**: `test(e2e): verify mobile UI polish, modals and system theme`

---

## Checks

**C1** - Título do Dashboard exibe somente mês e ano (ex.: `Novembro 2026`) sem a palavra `Dashboard` quando há orçamento carregado (DASH-01, AC 1)
Proof: run unit | should render only competence month and year without Dashboard word in title

**C2** - Título do Dashboard exibe `Visão Geral` sem a palavra `Dashboard` quando não há orçamentos (DASH-01, AC 2)
Proof: run unit | should render Visão Geral fallback title when no budget is loaded

**C3** - No Dashboard mobile (`375px`), seletor de mês fica em linha própria e os 2 botões de ação ficam lado a lado na mesma linha horizontal com rótulos concisos (DASH-02, AC 3)
Proof: `cd frontend && npx playwright test e2e/lumo-mvp.spec.ts -g "mobile UI polish"`

**C4** - No Orçamento Mensal mobile (`375px`), botões de ação do cabeçalho ficam lado a lado e o botão de voltar fica posicionado à direita do título (BUDGET-01, NAV-01, AC 4 & AC 5)
Proof: `cd frontend && npx playwright test e2e/lumo-mvp.spec.ts -g "mobile UI polish"`

**C5** - No Orçamento Mensal mobile (`375px`), a busca textual ocupa largura total e os demais filtros ficam dispostos em 2 colunas (BUDGET-02, AC 6)
Proof: run unit | should arrange filters in a compact 2-column mobile grid with full-width search

**C6** - Abrir `<z-select [searchable]="true">` NÃO move o foco para `z-select-search`; clicar explicitamente na busca foca e filtra normalmente (SELECT-01, AC 7 & AC 8)
Proof: run unit | should not auto-focus search input when opening searchable select

**C7** - Cards de KPI do Dashboard e do Orçamento Mensal exibem `Recebido` e `Pago` (sem parênteses) e indicador `Previsto` com botão `(i)` e `zTooltip` (KPI-01, KPI-02, AC 1 & AC 2)
Proof: run unit | should render Recebido and Pago labels without parentheses and planned tooltip indicator

**C8** - `ZTooltipDirective` alterna abertura/fechamento por clique/toque, fecha ao clicar fora/`Escape`/scroll e mantém o popover clamped dentro da viewport (KPI-03, AC 3–5)
Proof: run unit | should toggle tooltip on click and clamp popover inside viewport bounds

**C9** - `<z-dialog>` e `<z-confirm-dialog>` adotam layout bottom-sheet no mobile (`< 640px`) com botões de rodapé lado a lado e mantêm modal centralizado no desktop (MODAL-01, MODAL-02, AC 1–3)
Proof: `cd frontend && npx playwright test e2e/lumo-mvp.spec.ts -g "mobile UI polish"`

**C10** - `ThemeService` inicia em `system`, resolve `prefers-color-scheme`, persiste `'system' | 'light' | 'dark'` em `localStorage` (`lumo-theme`), restaura após reload e reage em tempo real no modo `system` (THEME-01, THEME-02, AC 1–6)
Proof: run unit | should default to system theme, react to matchMedia changes, and persist chosen mode in localStorage

**C11** - `ThemeSelectorComponent` exibe popover com `Sistema`, `Claro` e `Escuro` com checkmark na opção ativa na sidebar desktop, drawer mobile e `/login`, sem sobrepor popover de perfil (THEME-03, AC 8 & AC 9)
Proof: run unit | should open theme selector popover with Sistema, Claro and Escuro options and persist selection

**C12** - Rodapé `© 2026 Lumo · Made by Tiago Godoy` (`data-testid="app-footer"`) é exibido nas telas autenticadas e na tela de Login em Light e Dark Mode (FOOTER-01, AC 1 & AC 2)
Proof: run unit | should render product footer with author credit

---

## Handoff

The feature's live state, written as it happens - a compaction gives no warning.

**Settled mid-build:** T1..T13
**Dispatched:** none
**Walked:** T1..T13 (all checks C1..C12 verified)
