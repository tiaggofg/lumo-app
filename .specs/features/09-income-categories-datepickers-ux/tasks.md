# 09 — Receitas (Categorias e Origem), Date/Month Pickers ZardUI e Botão Voltar Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, the walk, check_proofs, the Verifier and the screens sub-agent).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

---

**Spec**: `.specs/features/09-income-categories-datepickers-ux/spec.md`
**Design**: skipped (scope Medium — 1 migration SQL idempotente + 2 componentes ZardUI seguindo o padrão de `z-select` + correções reativas e ajustes de UI em páginas Angular existentes, sem alterações de arquitetura nem de contrato REST)
**Status**: Draft
**Approved**: [pending user approval]
**Build**: `cd backend && ./mvnw verify; cd frontend && npm run lint; cd frontend && npm run build; cd frontend && npm test -- --watch=false`
**Run unit**: `cd frontend && npm test -- --watch=false`
**Run backend-it**: `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT`

---

## Test Coverage Matrix

> Generated from codebase, project guidelines, and spec - confirm before Execute. Guidelines found: `AGENTS.md`, `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/persistence/LiquibaseMigrationIT.java`, `frontend/src/app/shared/ui/select/z-select.component.spec.ts`, `frontend/src/app/features/budgets/transaction-form-drawer.component.spec.ts`, `frontend/src/app/features/budgets/budget-list-page.component.spec.ts`, `frontend/src/app/features/budgets/budget-detail-page.component.spec.ts`, `frontend/src/app/features/recurrences/recurrences-page.component.spec.ts`, `frontend/src/app/features/catalog/catalog-page.component.spec.ts`, `frontend/e2e/lumo-mvp.spec.ts`.

| Code Layer | Required Test Type | Coverage Expectation | Location Pattern | Run Command |
| --- | --- | --- | --- | --- |
| Backend Liquibase Migration (`db/changelog/`) | integration | Verificação real em Testcontainers PostgreSQL de que a categoria `Reembolso / Rateio` (`INCOME`, ativa) existe após migração e que a migration é idempotente | `backend/src/test/java/**/LiquibaseMigrationIT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT` |
| Shared UI Primitives (`shared/ui/`) | unit | 1:1 para `<z-date-picker>` e `<z-month-picker>`: `ControlValueAccessor` (read/write ISO), formatação PT-BR, navegação de mês/ano, atalhos (`Hoje` / `Mês atual`), `Limpar`, `Escape`/click-outside, fallback para valor inválido e reposicionamento `top`/`bottom` | `frontend/src/app/shared/ui/**/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Barrel Exports (`shared/ui/index.ts`) | none | - (build gate only) | `frontend/src/app/shared/ui/index.ts` | build gate only |
| Feature Pages & Drawers (`features/`) | unit | 1:1 para reatividade de `type` → `availableCategories`/`statusOptions`, rótulos `Origem / Pagador` vs `Beneficiário`, exibição `De: <nome>`, filtro de categoria por aba, uso de `<z-date-picker>`/`<z-month-picker>` sem inputs nativos, aba `Beneficiários e Origens` e posição do botão Voltar | `frontend/src/app/features/**/*.spec.ts` | `cd frontend && npm test -- --watch=false` |
| Frontend E2E (`e2e/`) | e2e | Fluxo completo desktop (`1280x800`) e mobile (`390x844`): criar pessoa em `Beneficiários e Origens`, criar orçamento via `<z-month-picker>`, criar receita com categoria `Reembolso / Rateio` + `Origem / Pagador` + `<z-date-picker>`, validar `De: Irmã`, recorrência com `<z-month-picker>`, zero `type="date"`/`type="month"` e posição do botão Voltar | `frontend/e2e/*.spec.ts` | `cd frontend && npx playwright test --reporter=list` |

## Gate Check Commands

> Generated from codebase - confirm before Execute.

| Gate Level | When to Use | Command |
| --- | --- | --- |
| Quick | After frontend unit-only tasks | `cd frontend && npm test -- --watch=false` |
| Full | After integration or e2e tasks | `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT && cd ../frontend && npm test -- --watch=false && npx playwright test --reporter=list` |
| Build | After phase completion or barrel/config-only tasks | `cd frontend && npm run lint && npm run build && npm test -- --watch=false` |

---

## Execution Plan

Phases are ordered and run sequentially - each phase completes before the next begins, and tasks within a phase execute in order.

### Phase 1: Backend Seed & ZardUI Date/Month Pickers

```
T1 → T2 → T3 → T4
```

### Phase 2: Feature Pages Integration & E2E Verification

```
T5 → T6 → T7 → T8 → T9 → T10
```

---

## Task Breakdown

### T1: Add idempotent Liquibase seed migration for `Reembolso / Rateio` income category

**What**: Criar `backend/src/main/resources/db/changelog/004-seed-reimbursement-category.sql` inserindo a categoria `Reembolso / Rateio` (`INCOME`, `#0EA5E9`, `pi pi-users`, `active = TRUE`, id `10000000-0000-0000-0000-000000000013`) com `ON CONFLICT DO NOTHING` (protegendo tanto conflito de PK quanto índice único case-insensitive em `(LOWER(name), type)`), registrá-la em `backend/src/main/resources/db/changelog/db.changelog-master.yaml`, e adicionar asserção em `LiquibaseMigrationIT.java` verificando que `Reembolso / Rateio` existe como `INCOME` ativa após a execução das migrations.
**Where**: `backend/src/main/resources/db/changelog/004-seed-reimbursement-category.sql`
**Depends on**: None
**Reuses**: `backend/src/main/resources/db/changelog/002-seed-catalog.sql`, `backend/src/main/resources/db/changelog/db.changelog-master.yaml`, `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/persistence/LiquibaseMigrationIT.java`
**Requirement**: INC-05

**Done when**:

- [x] `004-seed-reimbursement-category.sql` está registrada em `db.changelog-master.yaml` e utiliza inserção idempotente (`ON CONFLICT DO NOTHING`).
- [x] `LiquibaseMigrationIT` valida que a categoria `Reembolso / Rateio` (`type = 'INCOME'`, `active = true`) está presente no banco após migração.
- [x] Gate check passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT`
- [x] Test count: >= 2 tests pass in `LiquibaseMigrationIT` (no silent deletions)

**Tests**: integration
**Gate**: full
**Commit**: `feat(catalog): seed Reembolso / Rateio income category`

---

### T2: Create ZardUI `<z-date-picker>` component

**What**: Criar o componente standalone `ZDatePickerComponent` (`<z-date-picker>`) em `frontend/src/app/shared/ui/date-picker/z-date-picker.component.ts` implementando `ControlValueAccessor` (recebe/emite string `YYYY-MM-DD` ou `""`/`null`), exibindo a data formatada em `dd/MM/yyyy` (PT-BR) ou placeholder, com popover de calendário mensal viewport-aware (`fixed z-[70]`, `placement` `bottom`/`top`), cabeçalho de navegação mês anterior/próximo em PT-BR, destaque para o dia selecionado e hoje, botão `"Hoje"`, botão de limpar (`showClear`, padrão `true`), fechamento por `Escape` ou clique fora, suporte completo a dark mode e fallback seguro para valores inválidos, com testes unitários co-localizados em `z-date-picker.component.spec.ts`.
**Where**: `frontend/src/app/shared/ui/date-picker/z-date-picker.component.ts`
**Depends on**: T1
**Reuses**: Padrão de `ControlValueAccessor` e posicionamento viewport-aware de `frontend/src/app/shared/ui/select/z-select.component.ts`
**Requirement**: DATE-01

**Done when**:

- [x] `ZDatePickerComponent` implementa `ControlValueAccessor` com `YYYY-MM-DD`, exibe `dd/MM/yyyy` em PT-BR e renderiza zero `<input type="date">`.
- [x] Popover de calendário permite navegar entre meses, selecionar dia, clicar em `"Hoje"`, limpar valor (`""`) quando `showClear` estiver ativo e fechar com `Escape` ou clique fora.
- [x] Valor inválido/vazio exibe placeholder sem erro e abre no mês/ano atual; reposicionamento `top`/`bottom` mantém popover dentro da viewport.
- [x] Testes unitários em `z-date-picker.component.spec.ts` cobrem formatação, seleção, navegação, `Hoje`, `Limpar`, `Escape`/click-outside e valor inválido.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 7 tests pass in `z-date-picker.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(ui): add ZardUI z-date-picker component`

---

### T3: Create ZardUI `<z-month-picker>` component

**What**: Criar o componente standalone `ZMonthPickerComponent` (`<z-month-picker>`) em `frontend/src/app/shared/ui/month-picker/z-month-picker.component.ts` implementando `ControlValueAccessor` (recebe/emite string `YYYY-MM` ou `""`/`null`), exibindo o mês formatado em PT-BR capitalizado (ex.: `"Novembro 2026"`) ou placeholder, com popover viewport-aware (`fixed z-[70]`, `placement` `bottom`/`top`) exibindo navegação de ano anterior/próximo (`< 2026 >`), grade 4x3 de meses (`Jan` a `Dez`), botão `"Mês atual"`, botão opcional de limpar (`showClear`, padrão `false`), fechamento por `Escape` ou clique fora, dark mode e fallback seguro para valores inválidos, com testes unitários co-localizados em `z-month-picker.component.spec.ts`.
**Where**: `frontend/src/app/shared/ui/month-picker/z-month-picker.component.ts`
**Depends on**: T2
**Reuses**: Padrão de `ControlValueAccessor` e posicionamento viewport-aware de `frontend/src/app/shared/ui/select/z-select.component.ts`
**Requirement**: DATE-02

**Done when**:

- [x] `ZMonthPickerComponent` implementa `ControlValueAccessor` com `YYYY-MM`, exibe `"Mês Ano"` em PT-BR e renderiza zero `<input type="month">`.
- [x] Popover exibe navegação de ano, grade de 12 meses (`Jan`..`Dez`), atalho `"Mês atual"` e fecha ao selecionar, pressionar `Escape` ou clicar fora.
- [x] Valor inválido/vazio exibe placeholder sem erro e abre no ano atual; reposicionamento `top`/`bottom` mantém popover dentro da viewport.
- [x] Testes unitários em `z-month-picker.component.spec.ts` cobrem formatação, seleção de mês, navegação de ano, `"Mês atual"`, `Escape`/click-outside e valor inválido.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 6 tests pass in `z-month-picker.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(ui): add ZardUI z-month-picker component`

---

### T4: Export `ZDatePickerComponent` and `ZMonthPickerComponent` in ZardUI barrel

**What**: Exportar `ZDatePickerComponent` e `ZMonthPickerComponent` em `frontend/src/app/shared/ui/index.ts`.
**Where**: `frontend/src/app/shared/ui/index.ts`
**Depends on**: T3
**Reuses**: `frontend/src/app/shared/ui/index.ts`
**Requirement**: DATE-01, DATE-02

**Done when**:

- [x] `ZDatePickerComponent` e `ZMonthPickerComponent` estão exportados por `frontend/src/app/shared/ui/index.ts`.
- [x] Gate check passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false`

**Tests**: none
**Gate**: build
**Commit**: `feat(ui): export date-picker and month-picker from barrel`

---

### T5: Fix reactive income categories, add contextual `Origem / Pagador` label, and integrate `<z-date-picker>` in `TransactionFormDrawerComponent`

**What**: Refatorar o estado de tipo (`selectedType = signal<TransactionType>('EXPENSE')`) em `TransactionFormDrawerComponent` para que `availableCategories()`, `statusOptions()` e os rótulos contextuais (`Origem / Pagador` / `"De quem vem?"` / `"Buscar origem..."` quando `INCOME`; `Beneficiário` / `"Selecione"` / `"Buscar beneficiário..."` quando `EXPENSE`) reajam imediatamente à troca de tipo (mantendo categoria inativa apenas enquanto o tipo coincidir ao editar), limpar `categoryId` ao trocar de tipo, e substituir `<input type="date">` por `<z-date-picker>` no campo `Vencimento (opcional)`, atualizando os testes em `transaction-form-drawer.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/transaction-form-drawer.component.ts`
**Depends on**: None (Phase 2 — follows Phase 1 completion)
**Reuses**: `ZDatePickerComponent`, `CatalogStoreService`
**Requirement**: INC-01, INC-02, ORIG-01, ORIG-02, DATE-04, DATE-06

**Done when**:

- [x] Trocar `Tipo` de `EXPENSE` para `INCOME` atualiza `availableCategories()` para categorias ativas de `INCOME`, limpa `categoryId`, atualiza o rótulo de `SETTLED` para `"Recebido"` e altera o campo de pessoa para `"Origem / Pagador"` (`placeholder="De quem vem?"`).
- [x] Trocar `Tipo` de `INCOME` para `EXPENSE` atualiza `availableCategories()` para categorias ativas de `EXPENSE`, limpa `categoryId`, atualiza `SETTLED` para `"Pago"` e restaura o rótulo para `"Beneficiário"`.
- [x] Editar lançamento `INCOME` com categoria `INCOME` inativa mantém a categoria visível até trocar para `EXPENSE`.
- [x] Campo `Vencimento (opcional)` usa `<z-date-picker>` (zero `<input type="date">`), emitindo `dueDate: null` quando limpo.
- [x] Testes unitários em `transaction-form-drawer.component.spec.ts` cobrem todas as transições acima.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 6 tests pass in `transaction-form-drawer.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `fix(budgets): reactive income categories, origin label and date picker`

---

### T6: Replace native month input with `<z-month-picker>` in `BudgetListPageComponent`

**What**: Substituir `<input type="month">` no modal `"Novo Orçamento Mensal"` de `BudgetListPageComponent` por `<z-month-picker>` mantendo `data-testid="competence-month-input"`, validação `YYYY-MM` e fluxo de criação de orçamento, atualizando `budget-list-page.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/budget-list-page.component.ts`
**Depends on**: T5
**Reuses**: `ZMonthPickerComponent`
**Requirement**: DATE-03, DATE-06

**Done when**:

- [x] Modal `"Novo Orçamento Mensal"` renderiza `<z-month-picker>` e não contém `<input type="month">`.
- [x] Selecionar competência via `<z-month-picker>` habilita `"Criar Orçamento"` e envia `YYYY-MM` corretamente para `BudgetsStoreService`.
- [x] Testes unitários em `budget-list-page.component.spec.ts` verificam o uso de `<z-month-picker>` e ausência de `<input type="month">`.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 4 tests pass in `budget-list-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(budgets): use z-month-picker when creating monthly budget`

---

### T7: Fix reactive income categories, contextual `Origem / Pagador` label, and integrate `<z-month-picker>` in `RecurrencesPageComponent`

**What**: Tornar o tipo da recorrência reativo via Signal (`selectedType = signal<TransactionType>('EXPENSE')`) em `RecurrencesPageComponent` para que `availableCategories()` atualize imediatamente ao trocar `Tipo` (limpando `categoryId` incompatível), exibir rótulo contextual `"Origem / Pagador"` em `INCOME` e `"Beneficiário"` em `EXPENSE`, e substituir ambos os `<input type="month">` (`Mês de início` e `Mês de término (inclusivo)`) por `<z-month-picker>`, atualizando `recurrences-page.component.spec.ts`.
**Where**: `frontend/src/app/features/recurrences/recurrences-page.component.ts`
**Depends on**: T6
**Reuses**: `ZMonthPickerComponent`, `CatalogStoreService`
**Requirement**: INC-03, ORIG-01, ORIG-02, DATE-05, DATE-06

**Done when**:

- [x] Trocar `Tipo` para `INCOME` ou `EXPENSE` no modal de recorrência atualiza `availableCategories()` imediatamente, limpa `categoryId` anterior e alterna o rótulo entre `"Origem / Pagador"` e `"Beneficiário"`.
- [x] Campos `Mês de início` e `Mês de término (inclusivo)` usam `<z-month-picker>` (zero `<input type="month">` no componente).
- [x] Testes unitários em `recurrences-page.component.spec.ts` cobrem troca de tipo, rótulo contextual e uso de `<z-month-picker>`.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 5 tests pass in `recurrences-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `fix(recurrences): reactive income categories, origin label and month pickers`

---

### T8: Update `BudgetDetailPageComponent` filters, income origin display (`De: <nome>`), and back button placement

**What**: Em `BudgetDetailPageComponent`: (1) filtrar as opções do dropdown de filtro `Categoria` conforme a aba ativa (`INCOME`, `EXPENSE` ou todas em `Todos`), limpando `categoryId` se ficar incompatível ao trocar de aba; (2) adaptar o placeholder do filtro de pessoa (`"Origem / Pagador"` em `Receitas`, `"Beneficiário"` em `Despesas`, `"Origem / Beneficiário"` em `Todos`); (3) exibir `"De: <beneficiaryName>"` em lançamentos `INCOME` com `beneficiaryName` na tabela desktop e nos cards mobile; e (4) mover `[data-testid="budget-back-btn"]` de `budget-title-row` para `budget-header-actions` imediatamente após `new-transaction-btn` (no lado direito), exibindo ícone + `"Voltar"` no desktop (`>= 640px`) e botão compacto apenas com ícone `pi-arrow-left` na mesma linha no mobile (`< 640px`), atualizando `budget-detail-page.component.spec.ts`.
**Where**: `frontend/src/app/features/budgets/budget-detail-page.component.ts`
**Depends on**: T7
**Reuses**: `BudgetsStoreService`, `CatalogStoreService`
**Requirement**: INC-04, ORIG-03, ORIG-04, BACK-01, BACK-02, BACK-03

**Done when**:

- [x] Filtro `Categoria` exibe apenas categorias do tipo da aba ativa e limpa `categoryId` quando incompatível ao trocar de aba.
- [x] Placeholder do filtro de pessoa muda para `"Origem / Pagador"`, `"Beneficiário"` ou `"Origem / Beneficiário"` conforme a aba ativa.
- [x] Lançamentos `INCOME` com `beneficiaryName` exibem `"De: <beneficiaryName>"` na tabela desktop e nos cards mobile.
- [x] `[data-testid="budget-back-btn"]` está dentro de `[data-testid="budget-header-actions"]`, imediatamente após `[data-testid="new-transaction-btn"]`, fora de `[data-testid="budget-title-row"]`, com texto `"Voltar"` em `sm:inline` e compacto em mobile na mesma linha.
- [x] Testes unitários em `budget-detail-page.component.spec.ts` cobrem todos os 4 comportamentos.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 8 tests pass in `budget-detail-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(budgets): income origin display, tab category filter and back btn`

---

### T9: Rename Beneficiaries tab and copy to `Beneficiários e Origens` in `CatalogPageComponent`

**What**: Atualizar `CatalogPageComponent` para renomear a aba de `"Beneficiários"` para `"Beneficiários e Origens"` e ajustar subtítulo/descrição da página deixando claro que o cadastro atende tanto destinatários de despesas quanto origens/pagadores de receitas, atualizando `catalog-page.component.spec.ts`.
**Where**: `frontend/src/app/features/catalog/catalog-page.component.ts`
**Depends on**: T8
**Reuses**: `CatalogStoreService`
**Requirement**: ORIG-05

**Done when**:

- [x] Aba `[data-testid="tab-beneficiaries"]` exibe `"Beneficiários e Origens"` e descrição da página menciona origens/pagadores de receitas.
- [x] Testes unitários em `catalog-page.component.spec.ts` verificam o novo rótulo e o fluxo de cadastro preservado.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false`
- [x] Test count: >= 3 tests pass in `catalog-page.component.spec.ts` (no silent deletions)

**Tests**: unit
**Gate**: quick
**Commit**: `feat(catalog): label beneficiaries tab as Beneficiários e Origens`

---

### T10: Add Playwright E2E coverage for income categories, origin/payer, custom pickers, and back button placement

**What**: Atualizar `frontend/e2e/lumo-mvp.spec.ts` (desktop e mobile) para cobrir de ponta a ponta: (1) cadastro de `"Irmã"` em Cadastros → `"Beneficiários e Origens"`; (2) criação de orçamento via `<z-month-picker>`; (3) criação de receita com categoria `"Reembolso / Rateio"`, `"Origem / Pagador"` = `"Irmã"` e vencimento via `<z-date-picker>`, validando `"De: Irmã"` na listagem; (4) criação de recorrência de receita com `<z-month-picker>`; (5) verificação de zero inputs nativos `input[type="date"]` / `input[type="month"]`; e (6) verificação geométrica em desktop (`1280x800`) e mobile (`390x844`) de que `[data-testid="budget-back-btn"]` está à direita de `[data-testid="new-transaction-btn"]` na mesma linha e navega para `/budgets`.
**Where**: `frontend/e2e/lumo-mvp.spec.ts`
**Depends on**: T9
**Reuses**: Fixtures e helpers de autenticação dev-login existentes em `frontend/e2e/lumo-mvp.spec.ts`
**Requirement**: INC-01, INC-03, INC-05, ORIG-01, ORIG-03, ORIG-05, DATE-03, DATE-04, DATE-05, DATE-06, BACK-01, BACK-02, BACK-03

**Done when**:

- [x] Cenários E2E desktop e mobile cobrem o fluxo completo de receita com `Reembolso / Rateio` + `Origem / Pagador` (`De: Irmã`), `<z-month-picker>`, `<z-date-picker>`, ausência de inputs nativos e posição do botão Voltar.
- [x] Gate check passes: `cd frontend && npm test -- --watch=false && npx playwright test --reporter=list`
- [x] Zero erros de console durante a execução E2E.

**Tests**: e2e
**Gate**: full
**Commit**: `test(e2e): cover income origin, custom date pickers and back button`

---

## Checks

**C1** - Categoria `Reembolso / Rateio` (`INCOME`, ativa) é criada de forma idempotente via Liquibase (INC-05, AC 5)
Proof: run backend-it | LiquibaseMigrationIT

**C2** - `<z-date-picker>` formata em `dd/MM/yyyy`, emite `YYYY-MM-DD`, suporta `Hoje`, `Limpar`, `Escape` e fallback para valor inválido (DATE-01, AC 1)
Proof: run unit | ZDatePickerComponent

**C3** - `<z-month-picker>` formata em PT-BR (`Mês Ano`), emite `YYYY-MM`, suporta navegação de ano, `Mês atual`, `Escape` e fallback para valor inválido (DATE-02, AC 2)
Proof: run unit | ZMonthPickerComponent

**C4** - Trocar `Tipo` entre `EXPENSE` e `INCOME` em `TransactionFormDrawerComponent` atualiza `availableCategories`, status `Recebido`/`Pago`, rótulo `Origem / Pagador` vs `Beneficiário` e usa `<z-date-picker>` (INC-01, INC-02, ORIG-01, ORIG-02, DATE-04, AC 1-2)
Proof: run unit | TransactionFormDrawerComponent

**C5** - Modal Novo Orçamento em `BudgetListPageComponent` usa `<z-month-picker>` sem `<input type="month">` (DATE-03, DATE-06, AC 3)
Proof: run unit | BudgetListPageComponent

**C6** - `RecurrencesPageComponent` atualiza categorias e rótulo `Origem / Pagador` ao trocar `Tipo` e usa `<z-month-picker>` em início e término (INC-03, ORIG-01, ORIG-02, DATE-05, DATE-06, AC 3-5)
Proof: run unit | RecurrencesPageComponent

**C7** - `BudgetDetailPageComponent` filtra categorias por aba, adapta placeholder de pessoa, exibe `De: <beneficiaryName>` em `INCOME` e posiciona `budget-back-btn` à direita de `new-transaction-btn` em `budget-header-actions` (INC-04, ORIG-03, ORIG-04, BACK-01, BACK-02, BACK-03, AC 1-4)
Proof: run unit | BudgetDetailPageComponent

**C8** - `CatalogPageComponent` exibe aba `"Beneficiários e Origens"` (ORIG-05, AC 5)
Proof: run unit | CatalogPageComponent

**C9** - Fluxo completo E2E (desktop e mobile): receita `Reembolso / Rateio` com `Origem / Pagador` (`De: Irmã`), `<z-month-picker>`, `<z-date-picker>`, zero inputs nativos e posição do botão Voltar (INC-01, ORIG-03, DATE-06, BACK-01, BACK-02, BACK-03)
Proof: `cd frontend && npx playwright test e2e/lumo-mvp.spec.ts --reporter=list`

---

## Handoff

The feature's live state, written as it happens - a compaction gives no warning.

**Settled mid-build:** none
**Dispatched:** none
**Walked:** none

---

## Phase Execution Map

```
Phase 1 → Phase 2

Phase 1:  T1 → T2 → T3 → T4
Phase 2:  T5 → T6 → T7 → T8 → T9 → T10
```
