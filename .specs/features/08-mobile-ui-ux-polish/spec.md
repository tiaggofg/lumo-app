# Mobile UI/UX Polish Specification

**Status**: Approved
**Approved**: 2026-11-28 - user: "spec aprovada"

## Problem Statement

Em dispositivos móveis (375px–430px), o Lumo apresenta pontos de atrito visual e ergonômico: botões de cabeçalho e filtros empilham verticalmente consumindo excesso de tela, selects pesquisáveis (`z-select`) forçam a abertura automática do teclado virtual ao abrir o dropdown, o botão de voltar no detalhe do orçamento fica visualmente deslocado à esquerda do título, os KPIs exibem rótulos redundantes entre parênteses sem indicar que o valor principal é previsto, os modais não são otimizados para toque/tela estreita, o tema ignora a preferência do sistema operacional e o produto ainda não exibe um rodapé institucional. Refinar esses pontos eleva o acabamento profissional do aplicativo no mobile e no desktop.

## Goals

- [x] Eliminar empilhamento vertical desnecessário de botões de ação e filtros no Dashboard e no Orçamento Mensal em viewports mobile (`375px`–`639px`).
- [x] Garantir que selects pesquisáveis (`z-select`) nunca forcem foco automático nem abertura do teclado virtual ao abrir o menu suspenso.
- [x] Padronizar os KPIs do Dashboard e do Orçamento Mensal com rótulos diretos (`Recebido`, `Pago`) e indicação clara + tooltip interativo (hover e toque) de que o valor em destaque é previsto.
- [x] Adaptar modais (`z-dialog` e `z-confirm-dialog`) para experiência mobile refinada (bottom-sheet e ações de rodapé lado a lado) mantendo o visual desktop intacto.
- [x] Suportar detecção automática e reativa do tema do sistema operacional (`system` | `light` | `dark`) com seletor popover acessível em todas as entradas de tema.
- [x] Exibir o rodapé discreto `© 2026 Lumo · Made by Tiago Godoy` nas telas autenticadas e na tela de Login.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Alterações de backend, banco de dados ou contratos da API `/api/v1` | Esta entrega trata exclusivamente de refinamentos de UI/UX no frontend Angular. |
| Redesenho estrutural dos gráficos Chart.js ou alteração dos rótulos internos da legenda do gráfico de status | Fora do escopo de KPIs e controles mobile solicitados; os gráficos existentes apenas reagem automaticamente ao novo tema do sistema. |
| Páginas de Recorrências (`recurrences-page`), Lista de Orçamentos (`budget-list-page`) e Cadastros (`catalog-page`) além dos benefícios automáticos de `z-dialog`, `z-select`, tema e rodapé | Essas telas já possuem botão único no cabeçalho e herdam automaticamente os primitivos atualizados (`z-dialog`, `z-select`, `AppShellComponent`). |
| Gesto de arrastar (swipe-to-dismiss) nos modais bottom-sheet | Evita complexidade de gestos touch customizados com conflito de scroll interno; fechamento continua por botão `X`, clique no backdrop ou `Escape`. |

---

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Refinamento de modais no mobile | Adaptar `z-dialog` (bottom-sheet no `< 640px`) e rodapés de modais (ações lado a lado) mantendo modal centralizado no desktop | Confirmado pelo usuário na etapa de discussão (`context.md`). | y |
| Layout dos controles de cabeçalho no mobile | Dashboard: seletor de mês em linha própria + 2 botões lado a lado (`Lançamentos` / `Orçamentos`); Orçamento Mensal: 2 botões lado a lado (`Gráficos` / `Novo`); rótulos completos em `>= 640px` | Confirmado pelo usuário na etapa de discussão (`context.md`). | y |
| Indicador de valor previsto nos KPIs | Rótulo discreto `"Previsto"` + ícone `(i)` com tooltip interativo (hover/focus no desktop e clique/toque no mobile) | Confirmado pelo usuário na etapa de discussão (`context.md`). | y |
| Controle de seleção de tema (`system` / `light` / `dark`) | Popover/menu compacto ao clicar no botão de tema listando `Sistema`, `Claro` e `Escuro` com checkmark, padrão inicial `Sistema` | Confirmado pelo usuário na etapa de discussão (`context.md`). | y |
| Rodapé institucional | Exibir `© 2026 Lumo · Made by Tiago Godoy` nas telas autenticadas (`AppShellComponent`) e na tela de Login (`LoginPageComponent`) | Confirmado pelo usuário na etapa de discussão (`context.md`). | y |
| Título de fallback do Dashboard sem orçamentos | Exibir `"Visão Geral"` no lugar de `"Dashboard Financeiro"` quando não houver orçamento selecionado | Coerente com a remoção da palavra `"Dashboard"` do título principal; o contexto da seção já aparece no eyebrow superior e na navegação. | y |
| Grade de filtros do Orçamento Mensal no mobile | Busca textual em largura total na primeira linha; demais selects e botão `"Limpar filtros"` distribuídos em 2 colunas (`grid-cols-2`) abaixo de `640px` | Reduz a altura vertical do bloco de filtros no mobile mantendo toque confortável. | y |
| Texto do rodapé do card de Saldo nos KPIs | Manter `"Saldo Realizado"` no rodapé do card de Saldo (pois não possui parênteses) e usar `"Previsto"` + tooltip no valor principal | Atende exatamente à remoção de parênteses (`Realizado (Recebido)` → `Recebido`, `Realizado (Pago)` → `Pago`) preservando clareza contábil do saldo. | y |
| Dimensões implícitas (segurança, concorrência, auth, APIs externas, persistência remota) | Apenas `localStorage` (`lumo-theme`) e `matchMedia` entram em escopo; dimensões restantes N/A por ser feature exclusivamente de apresentação no frontend sem chamadas de rede novas | Mantém a especificação focada e sem requisitos artificiais. | y |

**Open questions:** none - all resolved or logged above (required before the spec is confirmed).

---

## User Stories

### P1: Dashboard e Orçamento Mensal Responsivos no Mobile ⭐ MVP

**User Story**: As a mobile Lumo user, I want clean headers, non-stacked action buttons, a right-aligned back button on mobile, and a compact filter layout without forced keyboard popups so that managing my monthly budget on a phone feels fast and professional.

**Why P1**: Resolves the primary daily mobile friction reported on the two most frequently used screens (`/dashboard` and `/budgets/:id`).

**Acceptance Criteria**:

1. WHEN a budget detail is loaded on `/dashboard` THEN the system SHALL render `data-testid="dashboard-title"` containing only the formatted competence month and year (e.g., `Novembro 2026`) without the word `Dashboard`.
2. WHILE no budget is loaded on `/dashboard` the system SHALL render `data-testid="dashboard-title"` as `Visão Geral` without the word `Dashboard`.
3. WHILE the viewport width is below `640px` on `/dashboard` with at least one budget THEN the system SHALL render the month selector spanning full width on the first row and the two action links (`dashboard-open-budget-btn` and `dashboard-manage-budgets-link`) side-by-side in a 2-column horizontal row (`grid-cols-2`) with concise labels (`Lançamentos` and `Orçamentos`), while displaying full labels (`Ver lançamentos do mês` and `Gerenciar Orçamentos`) at viewport widths of `640px` and above.
4. WHILE the viewport width is below `640px` on `/budgets/:id` THEN the system SHALL render the header action buttons (`open-dashboard-charts-btn` and `new-transaction-btn`) side-by-side in a 2-column horizontal row (`grid-cols-2`) with concise labels (`Gráficos` and `Novo`), while displaying full labels (`Ver Gráficos no Dashboard` and `Novo Lançamento`) at viewport widths of `640px` and above.
5. WHILE the viewport width is below `640px` on `/budgets/:id` THEN the system SHALL position the back-navigation button (`Voltar para orçamentos`) on the right side opposite the title block (`flex-row-reverse justify-between`), and at viewport widths of `640px` and above SHALL position the back-navigation button on the left side adjacent to the title block.
6. WHILE the viewport width is below `640px` on `/budgets/:id` THEN the system SHALL render the filter search input spanning full width on the first row and the remaining filter controls (`Status`, `Categoria`, `Beneficiário`, and `Limpar filtros`) arranged in a 2-column grid (`grid-cols-2`).
7. WHEN a user opens any searchable `<z-select>` dropdown THEN the system SHALL NOT programmatically focus the internal search input (`data-testid="z-select-search"`), keeping `document.activeElement` off the search input until the user explicitly clicks or taps on the search input itself.
8. WHEN a user explicitly clicks or taps the search input inside an open `<z-select>` THEN the system SHALL focus the search input and filter options as the user types.

**Independent Test**: Abrir `/dashboard` e `/budgets/:id` em viewport mobile (`375x812`) e desktop (`1440x900`), verificar título sem `"Dashboard"`, botões lado a lado na mesma linha horizontal, posição do botão de voltar, grade de filtros 2 colunas e confirmar que abrir `Categoria`/`Beneficiário`/`Selecionar mês` não move o foco para `z-select-search`.

---

### P1: Indicadores de KPI Claros e Tooltip Interativo no Touch ⭐ MVP

**User Story**: As a Lumo user on mobile or desktop, I want KPI cards to use direct indicator names (`Recebido`, `Pago`) without parentheses and clearly signal via label and interactive tooltip that the highlighted figure is planned and may change so that I never confuse planned totals with settled cash flow.

**Why P1**: Eliminates redundant parenthetical wording and prevents misinterpretation of planned vs. settled financial numbers on both core screens.

**Acceptance Criteria**:

1. The system SHALL render the realized income indicator label as `Recebido` and the realized expense indicator label as `Pago` (without `Realizado (...)` parentheses) in the KPI cards of both `/dashboard` and `/budgets/:id`.
2. The system SHALL display a subtle `Previsto` indicator alongside an accessible info button (`type="button"`) with `zTooltip` on the `Receitas`, `Despesas`, and `Saldo` KPI cards of both `/dashboard` and `/budgets/:id`, explaining that the highlighted amount is the planned total (including pending and estimated transactions) and may change.
3. WHEN a user hovers or focuses an element with `zTooltip` on desktop THEN the system SHALL display the tooltip popover (`data-testid="z-tooltip-popover"`) clamped within viewport bounds (`>= 8px` from left and right viewport edges) with wrapped text (`max-w-[260px]`) when needed.
4. WHEN a user clicks or taps an element with `zTooltip` THEN the system SHALL toggle the tooltip popover visibility open and closed so touch users can read tooltip explanations without hover.
5. WHILE a click-opened `zTooltip` popover is visible, WHEN the user clicks outside the host element, presses `Escape`, or scrolls the page THEN the system SHALL close the tooltip popover.

**Independent Test**: Inspecionar os cards de KPI no Dashboard e no Orçamento Mensal, confirmar ausência de `(Recebido)`/`(Pago)`, verificar rótulo `Previsto` + botão `(i)` e testar abertura/fechamento do tooltip por clique/toque em viewport `375x812` garantindo que o popover permaneça 100% dentro da largura da tela.

---

### P1: Experiência Refinada de Modais no Mobile ⭐ MVP

**User Story**: As a mobile Lumo user, I want dialogs and confirmation modals to feel native and comfortable on narrow screens with clean bottom-sheet presentation and side-by-side action buttons so that creating or editing transactions on mobile is effortless.

**Why P1**: Ensures forms (`Novo Lançamento`, `Editar Lançamento`, `Confirmar Valor Real`, `Novo Orçamento`, `Nova Recorrência`, `Nova Categoria/Beneficiário`) and confirmations (`z-confirm-dialog`) match the professional mobile ergonomics of the rest of the app.

**Acceptance Criteria**:

1. WHILE the viewport width is below `640px` and a `<z-dialog>` is visible THEN the system SHALL anchor the dialog container to the bottom of the viewport (`items-end`) spanning full width with top rounded corners (`rounded-t-2xl`), a subtle top visual handle indicator, comfortable mobile padding, and maximum height constrained to `90dvh`, while maintaining a centered rounded modal (`sm:items-center sm:rounded-2xl`) at `640px` and above.
2. WHILE the viewport width is below `640px` and a `<z-dialog>` footer contains 2 action buttons (in `TransactionFormDrawerComponent`, `ConfirmEstimateDialogComponent`, `BudgetListPageComponent`, `RecurrencesPageComponent`, `CatalogPageComponent`) or `<z-confirm-dialog>` is visible THEN the system SHALL render the footer action buttons side-by-side (`grid-cols-2`) with equal width and comfortable tap height, while preserving right-aligned inline buttons (`sm:flex sm:justify-end`) at `640px` and above.
3. WHEN a user presses `Escape`, clicks the close button (`data-testid="z-dialog-close"`), or clicks the backdrop (`data-testid="z-dialog-backdrop"`) on `<z-dialog>` THEN the system SHALL close the modal (unless an inner `<z-select>` panel is open on `Escape`, which closes only the select panel first).

**Independent Test**: Abrir `Novo Lançamento` e um diálogo de exclusão (`z-confirm-dialog`) em `375x812` e em `1440x900`; verificar alinhamento bottom-sheet no mobile, botões `Cancelar`/`Salvar` lado a lado sem corte horizontal e comportamento centralizado preservado no desktop.

---

### P1: Tema Automático do Sistema com Seletor Popover (`Sistema` / `Claro` / `Escuro`) ⭐ MVP

**User Story**: As a Lumo user, I want the application to automatically follow my device's dark or light theme by default and let me switch cleanly between `Sistema`, `Claro`, and `Escuro` so that the interface matches my environment without manual toggling.

**Why P1**: Core cross-cutting UX improvement affecting every screen, chart, and first-load experience.

**Acceptance Criteria**:

1. IF `localStorage` key `lumo-theme` is absent or contains an unrecognized value THEN `ThemeService` SHALL default `preference()` to `'system'` and resolve `isDark()` from `window.matchMedia('(prefers-color-scheme: dark)').matches`.
2. WHEN a user selects `'light'`, `'dark'`, or `'system'` via `ThemeService.setPreference(mode)` THEN the system SHALL persist the exact chosen mode (`'light'`, `'dark'`, or `'system'`) in browser `localStorage` under key `lumo-theme`, update `isDark()`, and synchronize the `dark` class on `document.documentElement`.
3. WHEN the user reloads the page or reopens the application in the same browser THEN `ThemeService` SHALL restore the persisted preference (`'system'`, `'light'`, or `'dark'`) from `localStorage` (`lumo-theme`) and apply the corresponding theme without reverting to a hardcoded default.
4. WHILE `ThemeService.preference()` is `'system'`, WHEN the operating system color scheme changes (`matchMedia` `change` event) THEN the system SHALL immediately update `isDark()` and toggle the `dark` class on `document.documentElement` without reloading the page.
5. WHILE `ThemeService.preference()` is `'light'` or `'dark'`, WHEN the operating system color scheme changes THEN the system SHALL keep the user's explicit persisted choice unchanged.
6. WHEN another browser tab updates `localStorage` key `lumo-theme` THEN `ThemeService` SHALL synchronize `preference()` and `isDark()` via the `window` `storage` event without requiring a reload.
7. WHEN the page loads before Angular bootstraps THEN an inline script in `frontend/src/index.html` SHALL read `localStorage.getItem('lumo-theme')` (falling back to `prefers-color-scheme: dark` when absent or `'system'`) and apply or remove the `dark` class on `<html>` immediately to prevent light/dark flash.
8. WHEN a user clicks the theme selector button in the desktop sidebar (expanded or collapsed), mobile navigation drawer, or `/login` page THEN the system SHALL open a compact popover menu (`data-testid="theme-selector-menu"`) displaying three options (`Sistema`, `Claro`, `Escuro`) with icons and a visible checkmark on the active preference.
9. WHEN a user chooses an option in the theme popover menu THEN the system SHALL persist and apply that preference immediately and close the popover menu; pressing `Escape` or clicking outside SHALL also close the popover menu without changing the active preference.

**Independent Test**: Limpar `localStorage`, emular `prefers-color-scheme: dark` e `light` no Playwright/Vitest, verificar aplicação automática do tema e reação em tempo real no modo `Sistema`, abrir o popover no desktop, mobile e `/login`, alternar para `Claro`/`Escuro`/`Sistema` e validar persistência após reload.

---

### P2: Rodapé Institucional do Produto

**User Story**: As a Lumo user, I want to see a clean, unobtrusive product footer crediting the author across the application so that the product looks polished and complete.

**Why P2**: Professional visual finishing touch requested for the product shell and login screen without blocking core financial operations.

**Acceptance Criteria**:

1. The system SHALL render a footer element (`data-testid="app-footer"`) displaying `© 2026 Lumo · Made by Tiago Godoy` at the bottom of the main content layout in `AppShellComponent` (pushed to the bottom of the viewport on short pages via flex layout) and at the bottom of `LoginPageComponent`.
2. The footer SHALL adapt cleanly to both Light Mode and Dark Mode and SHALL NOT overlap main content, modals, or fixed mobile navigation bars at `375px` or `1440px`.

**Independent Test**: Verificar `data-testid="app-footer"` visível com texto `© 2026 Lumo · Made by Tiago Godoy` em `/login`, `/dashboard` e `/budgets/:id` nos modos claro e escuro, em `375x812` e `1440x900`.

---

## Edge Cases

- IF `window.matchMedia` is unavailable or throws in a restricted browser/test environment THEN `ThemeService` SHALL safely fall back to light mode (`isDark() === false`) without throwing uncaught errors.
- IF `localStorage` throws `SecurityError` or quota error when reading/writing `lumo-theme` THEN `ThemeService` SHALL still update the in-memory signal and `<html class="dark">` class gracefully.
- IF a user already has legacy `lumo-theme` set to `'dark'` or `'light'` from a previous version THEN `ThemeService` SHALL honor that saved preference seamlessly on upgrade.
- WHEN a user taps an info `(i)` tooltip icon near the right edge of a `375px` mobile screen THEN `ZTooltipDirective` SHALL clamp the tooltip horizontally within `[8px, viewportWidth - tipWidth - 8px]` so no text is clipped off-screen.
- WHEN a user opens a searchable `<z-select>` inside a mobile bottom-sheet `<z-dialog>` THEN the dropdown SHALL open without triggering the virtual keyboard automatically, and pressing `Escape` SHALL close only the `<z-select>` panel while keeping the `<z-dialog>` open.
- WHEN the user opens the theme popover in `AppShellComponent` while the profile popover is open (or vice-versa) THEN the system SHALL close the previously open popover so the two popovers never overlap.

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| DASH-01 | P1: Dashboard e Orçamento Mensal Responsivos no Mobile | Tasks | In Tasks |
| DASH-02 | P1: Dashboard e Orçamento Mensal Responsivos no Mobile | Tasks | In Tasks |
| BUDGET-01 | P1: Dashboard e Orçamento Mensal Responsivos no Mobile | Tasks | In Tasks |
| BUDGET-02 | P1: Dashboard e Orçamento Mensal Responsivos no Mobile | Tasks | In Tasks |
| NAV-01 | P1: Dashboard e Orçamento Mensal Responsivos no Mobile | Tasks | In Tasks |
| SELECT-01 | P1: Dashboard e Orçamento Mensal Responsivos no Mobile | Tasks | In Tasks |
| KPI-01 | P1: Indicadores de KPI Claros e Tooltip Interativo no Touch | Tasks | In Tasks |
| KPI-02 | P1: Indicadores de KPI Claros e Tooltip Interativo no Touch | Tasks | In Tasks |
| KPI-03 | P1: Indicadores de KPI Claros e Tooltip Interativo no Touch | Tasks | In Tasks |
| MODAL-01 | P1: Experiência Refinada de Modais no Mobile | Tasks | In Tasks |
| MODAL-02 | P1: Experiência Refinada de Modais no Mobile | Tasks | In Tasks |
| THEME-01 | P1: Tema Automático do Sistema com Seletor Popover (`Sistema` / `Claro` / `Escuro`) | Tasks | In Tasks |
| THEME-02 | P1: Tema Automático do Sistema com Seletor Popover (`Sistema` / `Claro` / `Escuro`) | Tasks | In Tasks |
| THEME-03 | P1: Tema Automático do Sistema com Seletor Popover (`Sistema` / `Claro` / `Escuro`) | Tasks | In Tasks |
| FOOTER-01 | P2: Rodapé Institucional do Produto | Tasks | In Tasks |

**Coverage:** 15 total, 15 mapped to tasks, 0 unmapped.

---

## Sources

- Solicitação do usuário em 2026-11-28 (`Melhorias UI/UX` — Dashboard, Orçamento Mensal, Modais, Rodapé, Tema do Sistema e Botão de Voltar).
- `.specs/features/08-mobile-ui-ux-polish/context.md` — Decisões de UX confirmadas pelo usuário.
- `.specs/STATE.md` (`AD-009`, `AD-010`, `AD-012`) — Identidade visual Royal Indigo/Sky, suíte ZardUI e popover de perfil na sidebar.

---

## Success Criteria

- [x] Em viewport `375x812`, zero botões de ação de cabeçalho empilham verticalmente no Dashboard e no Orçamento Mensal e zero overflow horizontal ocorre na página (`scrollWidth <= innerWidth`).
- [x] Abrir qualquer `z-select` pesquisável não move foco para `z-select-search`; clicar explicitamente no campo de busca foca e filtra normalmente.
- [x] Todos os cards de KPI no Dashboard e no Orçamento Mensal exibem `Recebido` / `Pago` (sem parênteses) e indicador `Previsto` + tooltip funcional por hover e por toque.
- [x] Modais `z-dialog` e `z-confirm-dialog` abrem como bottom-sheet no mobile (`< 640px`) com botões de rodapé lado a lado e mantêm layout centralizado no desktop (`>= 640px`).
- [x] `ThemeService` inicia em `Sistema`, segue `prefers-color-scheme` em tempo real e oferece popover `Sistema` / `Claro` / `Escuro` em desktop, mobile e `/login`.
- [x] Rodapé `© 2026 Lumo · Made by Tiago Godoy` visível em `/login` e em todas as rotas autenticadas.
- [x] `npm run lint`, `npm run build`, `npm test -- --watch=false` e Playwright E2E (desktop + mobile) passam 100% verdes.
