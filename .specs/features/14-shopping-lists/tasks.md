# Shopping Lists Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, the walk, check_proofs, the Verifier and the screens sub-agent).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

---

**Design**: `.specs/features/14-shopping-lists/design.md`
**Status**: Approved
**Approved**: 2026-12-30 - user: "Sim, aprovo tasks.md e pode iniciar a implementação"
**Build**: (cd backend && ./mvnw test-compile); (cd frontend && npm run lint); (cd frontend && npx ng build)
**Run backend-unit**: `cd backend && ./mvnw test -Dtest=ShoppingListTest,ShoppingListItemTest,ShoppingListUseCasesTest,ShoppingListItemUseCasesTest,CleanArchitectureArchTest`
**Run backend-it**: `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT,AuthProtectionIT,ShoppingListPersistenceIT,ShoppingListReadModelIT,ShoppingListResourceIT,ShoppingListItemResourceIT,ShoppingListBatchActionsIT`
**Run frontend-unit**: `cd frontend && npx ng test --watch=false --include "src/app/features/shopping/**/*.spec.ts" --include "src/app/core/layout/app-shell.component.spec.ts"`

---

## Test Coverage Matrix

> Generated from codebase, project guidelines, and spec - confirm before Execute. Guidelines found: `AGENTS.md`, `.agents/rules/post-implementation-testing.md`, `.agents/rules/feature-naming-and-quality.md`, `backend/pom.xml`, `frontend/angular.json`, `frontend/playwright.config.ts`.

| Code Layer | Required Test Type | Coverage Expectation | Location Pattern | Run Command |
| --- | --- | --- | --- | --- |
| Liquibase SQL Schema | integration | Tables, CHECK constraints, indexes, zero FKs to financial tables | `backend/src/test/java/**/LiquibaseMigrationIT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT` |
| Backend Domain (`domain.shopping`) | unit | All branches, 1:1 spec ACs, bounds, HALF_UP math, `CleanArchitectureArchTest` | `backend/src/test/java/**/domain/shopping/*Test.java` | `cd backend && ./mvnw test -Dtest=ShoppingListTest,ShoppingListItemTest,CleanArchitectureArchTest` |
| Backend Application (`application.shopping`) | unit | All use cases: happy, 404, 422 read-only/transition, idempotency | `backend/src/test/java/**/application/shopping/*Test.java` | `cd backend && ./mvnw test -Dtest=ShoppingListUseCasesTest,ShoppingListItemUseCasesTest` |
| Backend Persistence & Read Model | integration | CRUD, cascade delete, batch updates, dynamic SQL aggregation, ordering | `backend/src/test/java/**/infrastructure/persistence/shopping/*IT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=ShoppingListPersistenceIT,ShoppingListReadModelIT` |
| Backend REST Resources & Auth | integration | All endpoints (`200`/`201`/`204`/`400`/`401`/`404`/`422` RFC 9457), idempotency, cascade | `backend/src/test/java/**/infrastructure/web/shopping/*IT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=AuthProtectionIT,ShoppingListResourceIT,ShoppingListItemResourceIT,ShoppingListBatchActionsIT` |
| Frontend Pure Rules (`shopping-list.utils`) | unit | Exact `BigInt` HALF_UP subtotal, summary recompute, chips, flat vs grouped, search | `frontend/src/app/features/shopping/shopping-list.utils.spec.ts` | `cd frontend && npx ng test --watch=false --include "src/app/features/shopping/shopping-list.utils.spec.ts"` |
| Frontend Store, Dialogs, Pages & Shell | unit | Signals, sequence guards, optimistic rollback, 404, dialogs, read-only UX, nav | `frontend/src/app/**/*.spec.ts` | `cd frontend && npx ng test --watch=false --include "src/app/features/shopping/**/*.spec.ts" --include "src/app/core/layout/app-shell.component.spec.ts"` |
| Full-Stack E2E (Desktop + Mobile) | e2e | Desktop (`1440x900`) & mobile (`390x844`), Light/Dark, zero console errors/overflow | `frontend/e2e/shopping-lists.spec.ts` | `cd frontend && npx playwright test e2e/shopping-lists.spec.ts --reporter=list` |

## Gate Check Commands

> Generated from codebase - confirm before Execute.

| Gate Level | When to Use | Command |
| --- | --- | --- |
| Quick | After backend or frontend unit-tested tasks | Backend: `cd backend && ./mvnw test` / Frontend: `cd frontend && npm run lint && npm test -- --watch=false` |
| Full | After backend integration-tested tasks | `cd backend && ./mvnw verify` |
| Build | After phase completion and final E2E task | `cd backend && ./mvnw verify && cd ../frontend && npm run lint && npm run build && npm test -- --watch=false && npx playwright test e2e/shopping-lists.spec.ts --reporter=list` |

---

## Execution Plan

Phases are ordered and run sequentially - each phase completes before the next begins, and tasks within a phase execute in order.

### Phase 1: Schema, Domain & Persistence

```
T1 → T2 → T3 → T4 → T5
```

### Phase 2: Application Use Cases & REST API

```
T6 → T7 → T8 → T9 → T10
```

### Phase 3: Frontend Models, Pure Rules, Store & Dialogs

```
T11 → T12 → T13 → T14
```

### Phase 4: Frontend Pages, Navigation Wiring & Full-Stack E2E

```
T15 → T16 → T17 → T18
```

---

## Task Breakdown

### Phase 1: Schema, Domain & Persistence

#### T1: Create Liquibase migration for shopping lists and items

**What**: Create `006-create-shopping-lists.sql` with `shopping_lists` and `shopping_list_items` tables, CHECK constraints, `ON DELETE CASCADE`, and query indexes, register in `db.changelog-master.yaml`, and extend `LiquibaseMigrationIT`.
**Where**: `backend/src/main/resources/db/changelog/006-create-shopping-lists.sql`
**Depends on**: None
**Reuses**: `backend/src/main/resources/db/changelog/001-create-schema.sql`
**Requirement**: SHOP-01, SHOP-09, SHOP-10

**Done when**:

- [x] `shopping_lists` has no persisted total columns and enforces `status` × `completed_at` CHECK; `shopping_list_items` has `ON DELETE CASCADE`, `NUMERIC(8,3) > 0`, 10-unit CHECK, nullable `VARCHAR(60)` `section`, nullable `NUMERIC(10,2) >= 0` `unit_price`, and zero FKs to financial tables
- [x] `db.changelog-master.yaml` includes `db/changelog/006-create-shopping-lists.sql`
- [x] `LiquibaseMigrationIT.java` asserts both tables, indexes, and zero FKs to financial tables
- [x] Gate passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=LiquibaseMigrationIT` (all tests pass)

**Tests**: integration
**Gate**: full
**Commit**: `feat(shopping): add shopping lists database migration`

---

#### T2: Implement pure domain ShoppingList aggregate and isolation check

**What**: Create `ShoppingListStatus`, `ShoppingList` (`AggregateRoot<UUID>`), and `ShoppingListRepository` in pure Java, add `ShoppingListTest.java`, and add shopping isolation rule in `CleanArchitectureArchTest.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/shopping/`
**Depends on**: T1
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/budget/MonthlyBudget.java`
**Requirement**: SHOP-01, SHOP-03, SHOP-04, SHOP-05, SHOP-10

**Done when**:

- [x] `ShoppingList` enforces `title` (`1..120`), optional `notes` (`<= 500`), `complete`, `reopen`, `ensureActiveForMutation`, `update`, and `touch`
- [x] `CleanArchitectureArchTest.java` asserts `..domain.shopping..` has zero dependencies on financial domain packages or frameworks
- [x] `ShoppingListTest.java` passes (`>= 8` tests) via `cd backend && ./mvnw test -Dtest=ShoppingListTest,CleanArchitectureArchTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add ShoppingList domain aggregate`

---

#### T3: Implement pure domain ShoppingListItem aggregate and subtotal math

**What**: Create `ShoppingItemUnit`, `ShoppingListItem` (`AggregateRoot<UUID>`), and `ShoppingListItemRepository` with optional free-text `section` (`<= 60`), `HALF_UP` subtotal calculation, `markPurchased`, and `duplicateFor`, plus `ShoppingListItemTest.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/shopping/ShoppingListItem.java`
**Depends on**: T2
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/shared/Money.java`
**Requirement**: SHOP-06, SHOP-07, SHOP-08, SHOP-09, SHOP-10, SHOP-16

**Done when**:

- [x] `ShoppingItemUnit` supports all 10 units (`UN`, `KG`, `G`, `L`, `ML`, `PCT`, `CX`, `DZ`, `M`, `PAR`)
- [x] `ShoppingListItem` applies defaults (`1`, `UN`, `null` section/price/notes, `purchased=false`), validates bounds, computes `HALF_UP` `subtotal()` (`0.333 * 29.90 = 9.96`), and implements `duplicateFor`
- [x] `ShoppingListItemTest.java` passes (`>= 10` tests) via `cd backend && ./mvnw test -Dtest=ShoppingListItemTest,CleanArchitectureArchTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add ShoppingListItem domain aggregate`

---

#### T4: Implement JPA entities and repository adapters for shopping

**What**: Create `ShoppingListJpaEntity`, `ShoppingListItemJpaEntity`, `ShoppingListJpaRepositoryAdapter`, and `ShoppingListItemJpaRepositoryAdapter`, plus `ShoppingListPersistenceIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/shopping/`
**Depends on**: T3
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/budget/MonthlyBudgetJpaEntity.java`
**Requirement**: SHOP-01, SHOP-03, SHOP-06, SHOP-07, SHOP-08, SHOP-16, SHOP-17, SHOP-18

**Done when**:

- [x] Adapters support CRUD, `findByIdAndListId`, `findAllByListIdOrdered` (`createdAt ASC, id ASC`), `saveAll`, `deletePurchasedByListId`, `uncheckAllByListId`, and cascade delete
- [x] `ShoppingListPersistenceIT.java` passes (`>= 5` tests) via `cd backend && ./mvnw verify -DskipUTs -Dit.test=ShoppingListPersistenceIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(shopping): add JPA entities and repository adapters`

---

#### T5: Implement ShoppingListReadModelPort and SQL aggregation adapter

**What**: Create `ShoppingListReadModelPort` and `ShoppingListReadModelAdapter` computing dynamic counts/totals (`SUM(ROUND(quantity * unit_price, 2))`) and deterministic ordering, plus `ShoppingListReadModelIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/shopping/ShoppingListReadModelAdapter.java`
**Depends on**: T4
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/budget/BudgetReadModelAdapter.java`
**Requirement**: SHOP-02, SHOP-09

**Done when**:

- [x] Computes `totalItemsCount`, `purchasedItemsCount`, `pricedItemsCount`, `cartTotal`, and `estimatedTotal` dynamically in SQL
- [x] Orders `ACTIVE` (`updated_at DESC, created_at DESC`), `COMPLETED` (`completed_at DESC, updated_at DESC`), and items (`created_at ASC, id ASC`)
- [x] `ShoppingListReadModelIT.java` passes (`>= 4` tests, including `0.333 * 29.90 = 9.96`) via `cd backend && ./mvnw verify -DskipUTs -Dit.test=ShoppingListReadModelIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(shopping): add dynamic SQL read model adapter`

---

### Phase 2: Application Use Cases & REST API

#### T6: Implement shopping list lifecycle use cases

**What**: Create `@Query`/`@Command` list use cases (`ListShoppingListsUseCase`, `GetShoppingListDetailUseCase`, `CreateShoppingListUseCase`, `UpdateShoppingListUseCase`, `DeleteShoppingListUseCase`, `CompleteShoppingListUseCase`, `ReopenShoppingListUseCase`) plus `ShoppingListUseCasesTest.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/shopping/`
**Depends on**: T5
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/budget/CreateMonthlyBudgetUseCase.java`
**Requirement**: SHOP-01, SHOP-02, SHOP-03, SHOP-04, SHOP-05

**Done when**:

- [x] All 7 use cases inject `Clock` and throw `ResourceNotFoundException` (`404`) or `BusinessRuleViolationException` (`422`) per spec
- [x] `ShoppingListUseCasesTest.java` passes (`>= 10` tests) via `cd backend && ./mvnw test -Dtest=ShoppingListUseCasesTest,CleanArchitectureArchTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add shopping list lifecycle use cases`

---

#### T7: Implement item CRUD and batch reuse use cases

**What**: Create `@Command` use cases (`AddShoppingListItemUseCase`, `UpdateShoppingListItemUseCase`, `DeleteShoppingListItemUseCase`, `SetShoppingListItemPurchasedUseCase`, `DuplicateShoppingListUseCase`, `ClearPurchasedItemsUseCase`, `UncheckAllItemsUseCase`) plus `ShoppingListItemUseCasesTest.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/application/shopping/AddShoppingListItemUseCase.java`
**Depends on**: T6
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/application/transaction/CreateTransactionUseCase.java`
**Requirement**: SHOP-05, SHOP-06, SHOP-07, SHOP-08, SHOP-09, SHOP-16, SHOP-17, SHOP-18

**Done when**:

- [x] Item mutations enforce active list (`422`), item ownership (`404`), and touch `list.updatedAt`
- [x] `DuplicateShoppingListUseCase` copies active/completed/empty lists with `purchased=false` and `keepPrices`; `ClearPurchasedItemsUseCase` and `UncheckAllItemsUseCase` are idempotent (`0` count) and reject `COMPLETED` (`422`)
- [x] `ShoppingListItemUseCasesTest.java` passes (`>= 12` tests) via `cd backend && ./mvnw test -Dtest=ShoppingListItemUseCasesTest,CleanArchitectureArchTest`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add item and batch reuse use cases`

---

#### T8: Expose ShoppingListResource CRUD and lifecycle REST endpoints

**What**: Create `ShoppingListResource` at `/api/v1/shopping-lists` (`GET`, `POST`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`, `PATCH /{id}/complete`, `PATCH /{id}/reopen`), add `/api/v1/shopping-lists` to `AuthProtectionIT.java`, and add `ShoppingListResourceIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/shopping/ShoppingListResource.java`
**Depends on**: T7
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/budget/BudgetResource.java`
**Requirement**: SHOP-01, SHOP-02, SHOP-03, SHOP-04, SHOP-05, SHOP-10

**Done when**:

- [x] Endpoints return exact status codes and RFC 9457 `application/problem+json` errors (including `400` on invalid `?status=`)
- [x] `AuthProtectionIT` asserts `401` on `/api/v1/shopping-lists`; `ShoppingListResourceIT` covers full lifecycle, `404`, `422`, and cascade delete
- [x] Gate passes: `cd backend && ./mvnw verify -DskipUTs -Dit.test=AuthProtectionIT,ShoppingListResourceIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(shopping): expose shopping list REST endpoints`

---

#### T9: Expose ShoppingListItemResource REST endpoints

**What**: Create `ShoppingListItemResource` at `/api/v1/shopping-lists/{listId}/items` (`POST`, `PUT /{itemId}`, `DELETE /{itemId}`, `PATCH /{itemId}/purchased`) and add `ShoppingListItemResourceIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/shopping/ShoppingListItemResource.java`
**Depends on**: T8
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/transaction/BudgetTransactionResource.java`
**Requirement**: SHOP-05, SHOP-06, SHOP-07, SHOP-08, SHOP-09, SHOP-10

**Done when**:

- [x] Supports quick-add defaults, duplicate item names, free-text `section`, idempotent `PATCH .../purchased`, and strict bounds/ownership/read-only enforcement
- [x] `ShoppingListItemResourceIT.java` passes (`>= 6` tests) via `cd backend && ./mvnw verify -DskipUTs -Dit.test=ShoppingListItemResourceIT`

**Tests**: integration
**Gate**: full
**Commit**: `feat(shopping): expose shopping list item REST endpoints`

---

#### T10: Expose duplicate, clear-purchased, and uncheck-all REST endpoints

**What**: Add `POST /{id}/duplicate`, `POST /{id}/clear-purchased`, and `POST /{id}/uncheck-all` to `ShoppingListResource` and add `ShoppingListBatchActionsIT.java`.
**Where**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/shopping/ShoppingListResource.java`
**Depends on**: T9
**Reuses**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/shopping/ShoppingListResource.java`
**Requirement**: SHOP-05, SHOP-16, SHOP-17, SHOP-18

**Done when**:

- [x] `ShoppingListBatchActionsIT.java` verifies duplicate (`keepPrices: true/false`, active/completed/empty), `clear-purchased`, and `uncheck-all` (`200`, `400`, `404`, `422`)
- [x] Full backend gate passes: `cd backend && ./mvnw verify` (zero failures)

**Tests**: integration
**Gate**: full
**Commit**: `feat(shopping): add duplicate and batch action endpoints`

---

### Phase 3: Frontend Models, Pure Rules, Store & Dialogs

#### T11: Create shopping models and pure calculation/grouping utils

**What**: Create `shopping.models.ts` and `shopping-list.utils.ts` (exact `BigInt` `HALF_UP` subtotal, `recomputeListSummary`, 11 preset + custom `buildSectionSuggestions`, flat-vs-grouped case-insensitive `partitionAndGroupItems`, instant search) plus `shopping-list.utils.spec.ts`.
**Where**: `frontend/src/app/features/shopping/shopping-list.utils.ts`
**Depends on**: T10
**Reuses**: `frontend/src/app/core/models/api.models.ts`
**Requirement**: SHOP-09, SHOP-12, SHOP-13, SHOP-14

**Done when**:

- [x] `computeItemSubtotal` uses exact integer `HALF_UP` (`0.333 * 29.90 === 9.96`, `1.005 * 1 === 1.01`)
- [x] `partitionAndGroupItems` renders flat when zero pending items have a section and groups case-insensitively (11 presets first, custom `pt-BR`, `"Sem seção"` last) when `>= 1` pending item has a section, with search over name/section/notes
- [x] `shopping-list.utils.spec.ts` includes test `should render flat list when unsectioned and group case-insensitively with presets first` (`>= 8` tests pass)
- [x] Gate passes: `cd frontend && npm run lint && npx ng test --watch=false --include "src/app/features/shopping/shopping-list.utils.spec.ts"`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add models and pure calculation/grouping utils`

---

#### T12: Implement ShoppingListsStoreService with optimistic toggle and sequence guards

**What**: Create `ShoppingListsStoreService` with signal state, monotonic stale-response sequence guards, `notFound` (`404`) tracking, CRUD/batch mutations, and optimistic `toggleItemPurchased` with rollback on failure (and detail reload on `422`), plus `shopping-lists-store.service.spec.ts`.
**Where**: `frontend/src/app/features/shopping/shopping-lists-store.service.ts`
**Depends on**: T11
**Reuses**: `frontend/src/app/features/budgets/budgets-store.service.ts`
**Requirement**: SHOP-11, SHOP-12, SHOP-13, SHOP-14, SHOP-15, SHOP-19

**Done when**:

- [x] Rapid tab/route switches discard stale responses; HTTP errors always clear loading flags; `404` sets `notFound`
- [x] `toggleItemPurchased` updates optimistically, reconciles on `200`, reverts snapshot on error, and reloads on `422`
- [x] `shopping-lists-store.service.spec.ts` includes test `should toggle purchased optimistically recompute totals and rollback on error` (`>= 8` tests pass)
- [x] Gate passes: `cd frontend && npm run lint && npx ng test --watch=false --include "src/app/features/shopping/shopping-lists-store.service.spec.ts"`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add ShoppingListsStoreService`

---

#### T13: Create list form and duplicate list ZardUI dialogs

**What**: Create `ShoppingListFormDialogComponent` (create/edit `title` + `notes`) and `DuplicateShoppingListDialogComponent` (pre-filled `"<título> (cópia)"` + `"Manter preços"` checked by default) with unit specs.
**Where**: `frontend/src/app/features/shopping/shopping-list-form-dialog.component.ts`
**Depends on**: T12
**Reuses**: `frontend/src/app/shared/ui/dialog/z-dialog.component.ts`
**Requirement**: SHOP-11, SHOP-15, SHOP-19

**Done when**:

- [x] Both dialogs enforce spec bounds/defaults and emit clean typed payloads
- [x] Co-located specs (`>= 6` tests) pass via `cd frontend && npm run lint && npx ng test --watch=false --include "src/app/features/shopping/*dialog.component.spec.ts"`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add list create/edit and duplicate dialogs`

---

#### T14: Create detailed ShoppingItemFormDialogComponent

**What**: Create `ShoppingItemFormDialogComponent` (`name`, `quantity`, 10 units, free-text `"Seção / Grupo"` with 1-tap preset + list-custom suggestion chips, BRL `unitPrice`, `notes`, live `Subtotal = quantity × unitPrice` preview, delete) plus `shopping-item-form-dialog.component.spec.ts`.
**Where**: `frontend/src/app/features/shopping/shopping-item-form-dialog.component.ts`
**Depends on**: T13
**Reuses**: `frontend/src/app/shared/ui/input-number/z-input-number.component.ts`
**Requirement**: SHOP-12

**Done when**:

- [x] Clicking a chip fills `"Seção / Grupo"`, custom text (`<= 60`) and clearing work, and live `Subtotal` updates as quantity/price change
- [x] `shopping-item-form-dialog.component.spec.ts` passes (`>= 5` tests) via `cd frontend && npm run lint && npx ng test --watch=false --include "src/app/features/shopping/shopping-item-form-dialog.component.spec.ts"`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add detailed item edit dialog`

---

### Phase 4: Frontend Pages, Navigation Wiring & Full-Stack E2E

#### T15: Create ShoppingListsPageComponent overview screen

**What**: Create `ShoppingListsPageComponent` (`/shopping-lists`) with `"Ativas"`/`"Concluídas"` tabs, list cards with progress and totals, loading placeholders, empty states, `"Nova lista"` redirecting to `:id`, `"Duplicar"`, and `"Excluir"` with `<z-confirm-dialog>`, plus `shopping-lists-page.component.spec.ts`.
**Where**: `frontend/src/app/features/shopping/shopping-lists-page.component.ts`
**Depends on**: T14
**Reuses**: `frontend/src/app/features/budgets/budget-list-page.component.ts`
**Requirement**: SHOP-11, SHOP-19

**Done when**:

- [x] Tabs, cards, create/duplicate redirects, and delete confirmation work per `SHOP-11` and `SHOP-19`
- [x] `shopping-lists-page.component.spec.ts` includes test `should switch tabs create list redirect and confirm delete` (`>= 5` tests pass)
- [x] Gate passes: `cd frontend && npm run lint && npx ng test --watch=false --include "src/app/features/shopping/shopping-lists-page.component.spec.ts"`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add shopping lists overview page`

---

#### T16: Create ShoppingListDetailPageComponent screen

**What**: Create `ShoppingListDetailPageComponent` (`/shopping-lists/:id`) with summary header, inline quick-add (`Enter` retaining focus), instant search, flat vs. section-grouped pending list, collapsible `"Comprados (N)"`, `>= 44x44px` mobile checkbox target, pending-items conclusion confirmation, read-only banner when `COMPLETED`, batch actions, and `404` state, plus `shopping-list-detail-page.component.spec.ts`.
**Where**: `frontend/src/app/features/shopping/shopping-list-detail-page.component.ts`
**Depends on**: T15
**Reuses**: `frontend/src/app/features/budgets/budget-detail-page.component.ts`
**Requirement**: SHOP-12, SHOP-13, SHOP-14, SHOP-15, SHOP-19

**Done when**:

- [x] Implements all `SHOP-12`..`SHOP-15` and `SHOP-19` interactions cleanly in Light and Dark modes
- [x] `shopping-list-detail-page.component.spec.ts` includes tests `should quick-add sequentially on Enter and open item edit dialog with live subtotal`, `should confirm pending items on complete and render read-only mode when completed`, and `should open duplicate modal with keepPrices checked and confirm clear-purchased and uncheck-all` (`>= 8` tests pass)
- [x] Gate passes: `cd frontend && npm run lint && npx ng test --watch=false --include "src/app/features/shopping/shopping-list-detail-page.component.spec.ts"`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): add shopping list detail page`

---

#### T17: Wire lazy routes and sidebar/drawer navigation

**What**: Register lazy routes `/shopping-lists` and `/shopping-lists/:id` under `authGuard` in `app.routes.ts`, add `"Lista de Compras"` (`pi pi-shopping-cart`) to `AppShellComponent.navItems`, and update `app-shell.component.spec.ts`.
**Where**: `frontend/src/app/core/layout/app-shell.component.ts`
**Depends on**: T16
**Reuses**: `frontend/src/app/app.routes.ts`
**Requirement**: SHOP-11

**Done when**:

- [x] Routes lazy-load both shopping pages under `authGuard`; desktop sidebar (expanded + collapsed tooltip) and mobile drawer render `"Lista de Compras"`
- [x] `app-shell.component.spec.ts` asserts `/shopping-lists` and `"Lista de Compras"`
- [x] Gate passes: `cd frontend && npm run lint && npm run build && npm test -- --watch=false`

**Tests**: unit
**Gate**: quick
**Commit**: `feat(shopping): wire shopping routes and shell navigation`

---

#### T18: Add full-stack Playwright E2E suite for desktop and mobile

**What**: Create `frontend/e2e/shopping-lists.spec.ts` validating full-stack flows on `desktop` (`1440x900`) and `mobile` (`390x844`) viewports (Light & Dark modes, zero console errors, zero horizontal overflow).
**Where**: `frontend/e2e/shopping-lists.spec.ts`
**Depends on**: T17
**Reuses**: `frontend/e2e/lumo-mvp.spec.ts`
**Requirement**: SHOP-11, SHOP-12, SHOP-13, SHOP-14, SHOP-15, SHOP-19

**Done when**:

- [x] Covers generic flat list, supermarket + custom section (`"Quarto"`) grouping & chip reuse, sequential `Enter` quick-add, edit modal live subtotal, checkbox toggle + totals, pending-items conclusion confirmation, read-only `COMPLETED`, reopen, duplicate (`keepPrices: true/false`), uncheck all, clear purchased, delete, and `404`
- [x] Asserts zero console/page errors and `scrollWidth <= clientWidth` on both `desktop` and `mobile`
- [x] Build gate passes: `cd backend && ./mvnw verify && cd ../frontend && npm run lint && npm run build && npm test -- --watch=false && npx playwright test e2e/shopping-lists.spec.ts --reporter=list`

**Tests**: e2e
**Gate**: build
**Commit**: `test(shopping): add desktop and mobile Playwright E2E suite`

---

## Checks

**C1** - `POST /api/v1/shopping-lists` creates an `ACTIVE` list returning `201` with zeroed dynamic summary and rejects invalid `title`/`notes` with `400` RFC 9457 (SHOP-01, AC 1)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListResourceIT

**C2** - `GET /api/v1/shopping-lists?status=` and `GET /api/v1/shopping-lists/{id}` return dynamically aggregated totals with deterministic ordering and `404` for missing IDs (SHOP-02, AC 2)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListResourceIT

**C3** - `PUT /api/v1/shopping-lists/{id}` updates active list metadata and `DELETE /api/v1/shopping-lists/{id}` atomically cascades deletion returning `204` (SHOP-03, AC 3)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListResourceIT

**C4** - `ShoppingList` transitions `ACTIVE -> COMPLETED` (`completedAt` set) and `COMPLETED -> ACTIVE` (`completedAt` cleared), rejecting incompatible transitions with `BusinessRuleViolationException` (SHOP-04, AC 4)
Proof: run backend-unit | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.domain.shopping.ShoppingListTest

**C5** - All mutating endpoints reject `COMPLETED` lists with HTTP `422` `application/problem+json` without altering persisted state (SHOP-05, AC 5)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListResourceIT

**C6** - `POST /api/v1/shopping-lists/{listId}/items` creates quick-add items with defaults, permits duplicate names, and returns `400` on invalid bounds (SHOP-06, AC 1)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListItemResourceIT

**C7** - `PUT` and `DELETE /api/v1/shopping-lists/{listId}/items/{itemId}` update all 10 units and optional free-text `section` (`<= 60`, blank -> `null`), remove with `204`, and return `404` on mismatch (SHOP-07, AC 2)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListItemResourceIT

**C8** - `PATCH /api/v1/shopping-lists/{listId}/items/{itemId}/purchased` idempotently sets `purchased` (`true`/`false`), updates `updatedAt`, and returns `200` (SHOP-08, AC 3)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListItemResourceIT

**C9** - Item `subtotal` rounds `quantity * unitPrice` using `HALF_UP` to BRL scale 2 (`0.333 * 29.90 = 9.96`, `null` when omitted) without persisted total columns (SHOP-09, AC 4)
Proof: run backend-unit | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemTest

**C10** - `io.github.tiaggofg.lumo.domain.shopping..` has zero framework imports and zero coupling to financial domains (SHOP-10, AC 5)
Proof: run backend-unit | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.architecture.CleanArchitectureArchTest

**C11** - Unauthenticated requests to `/api/v1/shopping-lists` return HTTP `401` `application/problem+json` via `AuthRequestFilter` (SHOP-10, AC 5)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.auth.AuthProtectionIT

**C12** - Liquibase migration creates `shopping_lists` and `shopping_list_items` with zero FKs to financial tables (SHOP-10, AC 5)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.persistence.LiquibaseMigrationIT

**C13** - Desktop sidebar (with collapsed tooltip) and mobile drawer expose `"Lista de Compras"` pointing to `/shopping-lists` (SHOP-11, AC 1)
Proof: run frontend-unit | ✓ app-shell.component.spec.ts > AppShellComponent > should render navigation links

**C14** - `/shopping-lists` renders `"Ativas"`/`"Concluídas"` tabs, progress/totals cards, `"Nova lista"` creation redirecting to `/shopping-lists/:id`, and delete confirmation (SHOP-11, AC 1)
Proof: run frontend-unit | ✓ shopping-lists-page.component.spec.ts > ShoppingListsPageComponent > should switch tabs create list redirect and confirm delete

**C15** - `/shopping-lists/:id` supports sequential quick-add on `Enter` keeping focus and opens Edit Item dialog with suggestion chips, free-text section, and live `Subtotal` preview (SHOP-12, AC 2)
Proof: run frontend-unit | ✓ shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should quick-add sequentially on Enter and open item edit dialog with live subtotal

**C16** - Pending items render flat when unsectioned and group case-insensitively (presets first, custom `pt-BR`, `"Sem seção"` last) when sectioned, with instant search (SHOP-13, AC 3)
Proof: run frontend-unit | ✓ shopping-list.utils.spec.ts > shopping-list.utils > should render flat list when unsectioned and group case-insensitively with presets first

**C17** - Checkbox activation optimistically updates item purchased state and totals and reverts cleanly on HTTP failure (SHOP-14, AC 4)
Proof: run frontend-unit | ✓ shopping-lists-store.service.spec.ts > ShoppingListsStoreService > should toggle purchased optimistically recompute totals and rollback on error

**C18** - Concluding with pending items confirms exact pending count and `COMPLETED` lists display `"Lista concluída — somente leitura"` blocking edits while offering Reopen/Duplicate/Delete (SHOP-15, AC 5)
Proof: run frontend-unit | ✓ shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should confirm pending items on complete and render read-only mode when completed

**C19** - `POST /api/v1/shopping-lists/{id}/duplicate` atomically duplicates active, completed, or empty lists with `purchased: false` and `keepPrices` returning `201` (SHOP-16, AC 1)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListBatchActionsIT

**C20** - `POST /api/v1/shopping-lists/{id}/clear-purchased` atomically removes purchased items on `ACTIVE` lists returning `{ removedCount }` idempotently and `422` on `COMPLETED` (SHOP-17, AC 2)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListBatchActionsIT

**C21** - `POST /api/v1/shopping-lists/{id}/uncheck-all` atomically resets `purchased = false` returning `{ updatedCount }` idempotently and `422` on `COMPLETED` (SHOP-18, AC 3)
Proof: run backend-it | Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.ShoppingListBatchActionsIT

**C22** - `"Duplicar"` opens modal with `"<título> (cópia)"` and `"Manter preços"` checked by default, and `"Limpar comprados"`/`"Desmarcar todos"` require confirmation (SHOP-19, AC 4)
Proof: run frontend-unit | ✓ shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should open duplicate modal with keepPrices checked and confirm clear-purchased and uncheck-all

**C23** - Full-stack desktop (`1280x800`) and mobile (`390x844`) Playwright E2E walk passes in Light and Dark modes with zero console errors and zero horizontal overflow (SHOP-11, SHOP-12, SHOP-13, SHOP-14, SHOP-15, SHOP-19)
Proof: walk - Playwright e2e/shopping-lists.spec.ts passing on desktop (1280x800) and mobile (390x844) with zero console errors and zero horizontal overflow

---

## Handoff

The feature's live state, written as it happens - a compaction gives no warning.

**Settled mid-build:** none
**Dispatched:** Batch 1 (Phase 1: T1-T5) at a70c207 (returned: c3d682b); Batch 2 (Phase 2: T6-T10) at c3d682b (returned: ec2534b); Batch 3 (Phases 3+4: T11-T18) at ec2534b (returned: a7fbbb1); Verifier (shopping-verifier) at 15207a6 (returned: FAIL, 14 findings closed in pass 1)
**Walked:** Playwright e2e/shopping-lists.spec.ts (desktop 1280x800 + mobile 390x844, Light + Dark, zero unexpected console/page errors, scrollWidth <= clientWidth): sign-in via POST /api/v1/auth/dev-login; P1 lists lifecycle (/shopping-lists tabs Ativas/Concluídas, empty states, create redirect to /shopping-lists/:id, delete confirm, 404 state at unknown ID); P1 items & UI (sequential Enter quick-add retaining focus, flat unsectioned list without headers, edit modal 0,333 kg x 29,90 = R$ 9,96, >=44x44px checkbox toggle, collapsible Comprados (1), Hortifruti preset + custom Quarto grouping + chip reuse + search keeping full-list totals, complete with exact pending count confirm, readonly banner + disabled checkboxes/row bodies in COMPLETED, reopen); P2 reuse/batch (duplicate keepPrices true/false, uncheck-all, clear-purchased). Result: 4 passed (35.5s).

---

## Phase Execution Map

```
Phase 1 → Phase 2 → Phase 3 → Phase 4
```
