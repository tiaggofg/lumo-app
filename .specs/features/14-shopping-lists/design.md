# Shopping Lists Design

**Spec**: `.specs/features/14-shopping-lists/spec.md`
**Context**: `.specs/features/14-shopping-lists/context.md`
**Status**: Approved

---

## Architecture Overview

O módulo de **Listas de Compras** segue integralmente as decisões arquiteturais ativas do Lumo (`AD-003`, `AD-004`, `AD-007`, `AD-009`, `AD-010`, `AD-011`): Clean Architecture + DDD puro no backend (Java 25 + Quarkus 3.33 + PostgreSQL/Liquibase), agregação dinâmica via Read Model SQL sem persistência de totais, contrato HTTP `/api/v1` com erros RFC 9457 (`application/problem+json`), autenticação via `AuthRequestFilter` e frontend Angular v22 (Standalone + Signals + ZardUI + Tailwind v4).

### Approach Exploration (Aggregate Boundary)

| Approach | Summary | Trade-offs | Decision |
| --- | --- | --- | --- |
| **A (Recommended): Dois Aggregate Roots independentes (`ShoppingList` + `ShoppingListItem`) + Read Model SQL (`ShoppingListReadModelPort`)** | Espelha `AD-004` (`MonthlyBudget` + `Transaction`): operações em itens individuais não hidratam a lista inteira; totais (`cartTotal`, `estimatedTotal`, contagens) são agregados dinamicamente em SQL; operações em lote (`duplicate`, `clear-purchased`, `uncheck-all`, `delete`) executam atomicamente dentro de `@Command` (`@Transactional`). | Mais interfaces/adaptadores de repositório, mas zero risco de dessincronização de totais, baixa contenção em toques rápidos no checkbox no mercado e aderência total ao estilo do projeto. | **Chosen** |
| **B: Aggregate Root único (`ShoppingList` contendo `List<ShoppingListItem>`)** | Toda mutação carrega e salva a lista junto com toda a coleção de itens. | Aumenta tráfego de banco e contenção em listas grandes (80+ itens) a cada toque de checkbox ou adição rápida via `Enter`. | Rejected |

### Component & Layer Flow

```mermaid
flowchart LR
    UI["Angular Pages & Dialogs\n(/shopping-lists, /shopping-lists/:id)"] --> Utils["Pure Rules Helper\n(shopping-list.utils.ts)"]
    UI --> Store["ShoppingListsStoreService\n(Signals + Optimistic Rollback)"]
    Store -->|HTTP /api/v1/shopping-lists/**| Filter["AuthRequestFilter\n(lumo_access JWT)"]
    Filter --> Res["ShoppingListResource &\nShoppingListItemResource"]
    Res --> UC["@Command / @Query Use Cases\n(application.shopping)"]
    UC --> Domain["Pure Domain\n(ShoppingList, ShoppingListItem)"]
    UC --> Repo["JPA Repository Adapters\n(shopping_lists, shopping_list_items)"]
    UC --> RM["ShoppingListReadModelAdapter\n(Dynamic SQL Aggregation)"]
    Repo --> PG[(PostgreSQL 17)]
    RM --> PG
```

### Key Request Flows

```mermaid
sequenceDiagram
    participant U as User (Mobile/Desktop)
    participant P as ShoppingListDetailPage
    participant S as ShoppingListsStoreService
    participant API as ShoppingListItemResource
    participant UC as SetShoppingListItemPurchasedUseCase
    participant DB as PostgreSQL

    U->>P: Tap item checkbox (>= 44x44px)
    P->>S: toggleItemPurchased(listId, itemId, true)
    S->>S: Snapshot state + optimistic update + recomputeListSummary()
    S->>API: PATCH /api/v1/shopping-lists/{listId}/items/{itemId}/purchased
    API->>UC: execute(listId, itemId, true)
    UC->>DB: Load ShoppingList (ensureActiveForMutation -> 422 if COMPLETED)
    UC->>DB: Load ShoppingListItem by (itemId, listId) -> 404 if missing
    UC->>DB: Save item (purchased=true) + touch list.updatedAt
    alt 200 OK
        API-->>S: Updated ShoppingListItemResponse
        S->>S: Reconcile item + recomputeListSummary()
    else 422 / 5xx / Network Error
        API-->>S: RFC 9457 ProblemDetail
        S->>S: Restore snapshot (revert checkbox & totals)
        Note over S,U: problemDetailInterceptor displays error toast
    end
```

### Where Business Rules Run

- **Backend Domain (`domain.shopping`)**: invariantes de estado (`ACTIVE`/`COMPLETED`, somente leitura em `COMPLETED`), validação de campos e limites, cálculo `HALF_UP` de `subtotal = quantity * unitPrice` (BRL escala 2) e lógica de cópia (`duplicateFor`). Testado por JUnit 5 (`ShoppingListTest`, `ShoppingListItemTest`) e blindado por `CleanArchitectureArchTest`.
- **Backend Read Model (`ShoppingListReadModelAdapter`)**: agregação dinâmica SQL de `totalItemsCount`, `purchasedItemsCount`, `pricedItemsCount`, `cartTotal` (`SUM` condicional com `ROUND(quantity * unit_price, 2)`), `estimatedTotal` e ordenação determinística (`ACTIVE`: `updated_at DESC, created_at DESC`; `COMPLETED`: `completed_at DESC, updated_at DESC`; itens: `created_at ASC, id ASC`). Testado por `ShoppingListReadModelIT` contra PostgreSQL real (Testcontainers).
- **Frontend Pure Helper (`shopping-list.utils.ts`)**: arredondamento `HALF_UP` via inteiros escalados (`BigInt`, idêntico a `BigDecimal`), recálculo de resumo para UI otimista, deduplicação de sugestões de seção (11 presets + customizadas da lista), modo plano vs. agrupado case-insensitive com presets em ordem canônica + customizadas `pt-BR` + `"Sem seção"` e busca instantânea por nome/seção/observação. Testado por Vitest (`shopping-list.utils.spec.ts`).

---

## Code Reuse Analysis

### Existing Components to Leverage

| Component | Location | How to Use |
| --- | --- | --- |
| Domain stereotypes & exceptions | `backend/src/main/java/io/github/tiaggofg/lumo/domain/stereotype/`, `domain/shared/` | Reutilizar `AggregateRoot<UUID>`, `Money` (BRL escala 2), `DomainValidationException` (`400`), `ResourceNotFoundException` (`404`) e `BusinessRuleViolationException` (`422`). |
| Application stereotypes & Clock | `backend/src/main/java/io/github/tiaggofg/lumo/application/stereotype/` | Anotar comandos com `@Command` (`@Transactional`) e consultas com `@Query` (`@ReadOnlyTransaction`); injetar `java.time.Clock`. |
| Read Model SQL pattern | `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/budget/BudgetReadModelAdapter.java` | Espelhar helpers `toUuid`, `toBigDecimal`, `toInstant` e agregação `LEFT JOIN` com `COALESCE(SUM(...), 0)`. |
| Auth filter & RFC 9457 mapper | `infrastructure/auth/AuthRequestFilter.java`, `infrastructure/web/error/ProblemDetailExceptionMapper.java` | Proteção automática para `/api/v1/shopping-lists/**` (`401`) e mapeamento automático de exceções de domínio para `application/problem+json`. |
| Store request sequencing pattern | `frontend/src/app/features/budgets/budgets-store.service.ts` | Espelhar sinais (`loadingList`, `loadingDetail`) e contadores monotônicos (`listRequestSeq`, `detailRequestSeq`) contra respostas fora de ordem. |
| ZardUI primitives | `frontend/src/app/shared/ui/index.ts` | Reutilizar `ZButtonComponent`, `ZDialogComponent`, `ZConfirmService`, `ZToastService`, `ZInputDirective`, `ZInputNumberComponent`, `ZSelectComponent`, `ZCheckboxComponent`, `ZBadgeComponent`, `ZTooltipDirective`. |
| App Shell & Auth guards | `frontend/src/app/core/layout/app-shell.component.ts`, `app.routes.ts` | Adicionar `"Lista de Compras"` (`pi pi-shopping-cart`) em `navItems` e registrar rotas lazy `/shopping-lists` e `/shopping-lists/:id` sob `authGuard`. |

### Integration Points

| System | Integration Method |
| --- | --- |
| Liquibase changelog | Incluir `db/changelog/006-create-shopping-lists.sql` em `backend/src/main/resources/db/changelog/db.changelog-master.yaml`. Zero chaves estrangeiras para tabelas financeiras. |
| REST API `/api/v1` | Expor `ShoppingListResource` (`/api/v1/shopping-lists`) e `ShoppingListItemResource` (`/api/v1/shopping-lists/{listId}/items`), automaticamente protegidos por `AuthRequestFilter` e expostos no OpenAPI. |
| Frontend Router & Shell | Registrar rotas lazy em `frontend/src/app/app.routes.ts` e item de navegação em `AppShellComponent.navItems`. |

---

## Components

### Backend Domain (`io.github.tiaggofg.lumo.domain.shopping`)

- **Purpose**: Modelar agregados puros, invariantes de ciclo de vida e cálculos monetários sem dependência de framework.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/domain/shopping/`
- **Interfaces**:
  - `ShoppingListStatus`: `ACTIVE`, `COMPLETED`.
  - `ShoppingItemUnit`: `UN`, `KG`, `G`, `L`, `ML`, `PCT`, `CX`, `DZ`, `M`, `PAR` + `parse(String raw)` (normaliza uppercase/trim; lança `DomainValidationException("unit", ...)`).
  - `ShoppingList implements AggregateRoot<UUID>`:
    - `create(String title, String notes, Instant now): ShoppingList`
    - `reconstitute(UUID id, String title, String notes, ShoppingListStatus status, Instant completedAt, Instant createdAt, Instant updatedAt): ShoppingList`
    - `ensureActiveForMutation(): void` (lança `BusinessRuleViolationException` se `COMPLETED`)
    - `update(String title, String notes, Instant now): ShoppingList` (exige `ACTIVE`)
    - `complete(Instant now): ShoppingList` (`ACTIVE -> COMPLETED`, define `completedAt`; lança `BusinessRuleViolationException` se já `COMPLETED`)
    - `reopen(Instant now): ShoppingList` (`COMPLETED -> ACTIVE`, limpa `completedAt`; lança `BusinessRuleViolationException` se já `ACTIVE`)
    - `touch(Instant now): ShoppingList` (atualiza `updatedAt` após mutações em itens)
  - `ShoppingListItem implements AggregateRoot<UUID>`:
    - `create(UUID shoppingListId, String name, BigDecimal quantity, ShoppingItemUnit unit, String section, BigDecimal unitPrice, String notes, Instant now): ShoppingListItem` (defaults: `quantity=1`, `unit=UN`, `section=null`, `unitPrice=null`, `notes=null`, `purchased=false`)
    - `reconstitute(...): ShoppingListItem`
    - `update(String name, BigDecimal quantity, ShoppingItemUnit unit, String section, BigDecimal unitPrice, String notes, Instant now): ShoppingListItem`
    - `markPurchased(boolean purchased, Instant now): ShoppingListItem`
    - `subtotal(): Money` (retorna `null` se `unitPrice == null`; senão `Money.of(quantity.multiply(unitPrice))`, que aplica `HALF_UP` escala 2)
    - `duplicateFor(UUID targetListId, boolean keepPrices, Instant now): ShoppingListItem` (sempre `purchased=false`; preserva `section` e `notes`; copia `unitPrice` apenas se `keepPrices`)
  - `ShoppingListRepository`: `save`, `findById`, `deleteById`.
  - `ShoppingListItemRepository`: `save`, `saveAll`, `findByIdAndListId`, `findAllByListIdOrdered`, `deleteById`, `deletePurchasedByListId`, `uncheckAllByListId`.
- **Dependencies**: apenas `java.*` e `io.github.tiaggofg.lumo.domain.{shared,stereotype}`.

### Backend Application (`io.github.tiaggofg.lumo.application.shopping`)

- **Purpose**: Orquestrar casos de uso transacionais (`@Command`) e consultas somente leitura (`@Query`).
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/application/shopping/`
- **Interfaces**:
  - `ShoppingListReadModelPort`:
    - `findAllByStatus(ShoppingListStatus status): List<ShoppingListSummaryOutput>` (quando `status == null`, retorna todas ordenadas por `ACTIVE` primeiro ou por `updatedAt DESC`; quando informado, aplica a ordenação específica de `SHOP-02`)
    - `findSummaryById(UUID id): Optional<ShoppingListSummaryOutput>`
    - `findDetailById(UUID id): Optional<ShoppingListDetailOutput>`
  - List Use Cases: `ListShoppingListsUseCase`, `GetShoppingListDetailUseCase`, `CreateShoppingListUseCase`, `UpdateShoppingListUseCase`, `DeleteShoppingListUseCase`, `CompleteShoppingListUseCase`, `ReopenShoppingListUseCase`.
  - Item Use Cases: `AddShoppingListItemUseCase`, `UpdateShoppingListItemUseCase`, `DeleteShoppingListItemUseCase`, `SetShoppingListItemPurchasedUseCase`.
  - Batch/Reuse Use Cases: `DuplicateShoppingListUseCase`, `ClearPurchasedItemsUseCase`, `UncheckAllItemsUseCase`.
- **Dependencies**: `domain.shopping`, `application.stereotype`, `jakarta.inject.Inject`, `java.time.Clock`.

### Backend Persistence (`io.github.tiaggofg.lumo.infrastructure.persistence.shopping`)

- **Purpose**: Persistir agregados via Hibernate ORM e executar agregações dinâmicas via SQL nativo no PostgreSQL.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/persistence/shopping/`
- **Interfaces**:
  - `ShoppingListJpaEntity` (`@Table(name = "shopping_lists")`) e `ShoppingListItemJpaEntity` (`@Table(name = "shopping_list_items")`).
  - `ShoppingListJpaRepositoryAdapter implements ShoppingListRepository` (usa `EntityManager.merge` / `find` / `createQuery` / `flush`).
  - `ShoppingListItemJpaRepositoryAdapter implements ShoppingListItemRepository` (inclui `DELETE FROM ShoppingListItemJpaEntity i WHERE i.shoppingListId = :listId AND i.purchased = true` retornando contagem deletada e `UPDATE ShoppingListItemJpaEntity i SET i.purchased = false, i.updatedAt = :now WHERE i.shoppingListId = :listId AND i.purchased = true` retornando contagem atualizada).
  - `ShoppingListReadModelAdapter implements ShoppingListReadModelPort` (agregação SQL usando `ROUND(i.quantity * i.unit_price, 2)` — em PostgreSQL, `ROUND(numeric, 2)` sobre números `>= 0` arredonda `HALF_UP`, idêntico ao domínio Java).
- **Reuses**: padrão de `BudgetReadModelAdapter` e `MonthlyBudgetJpaRepositoryAdapter`.

### Backend REST (`io.github.tiaggofg.lumo.infrastructure.web.shopping`)

- **Purpose**: Expor endpoints REST JSON sob `/api/v1/shopping-lists`.
- **Location**: `backend/src/main/java/io/github/tiaggofg/lumo/infrastructure/web/shopping/`
- **Endpoints**:
  - `ShoppingListResource` (`@Path("/api/v1/shopping-lists")`):
    - `GET /` (`?status=ACTIVE|COMPLETED`) → `200` `List<ShoppingListSummaryOutput>` (status inválido na query → `400`)
    - `POST /` (`{ title, notes? }`) → `201` `ShoppingListSummaryOutput`
    - `GET /{id}` → `200` `ShoppingListDetailOutput` (`404`)
    - `PUT /{id}` (`{ title, notes? }`) → `200` `ShoppingListSummaryOutput` (`400`, `404`, `422`)
    - `DELETE /{id}` → `204` (`404`)
    - `PATCH /{id}/complete` → `200` `ShoppingListSummaryOutput` (`404`, `422`)
    - `PATCH /{id}/reopen` → `200` `ShoppingListSummaryOutput` (`404`, `422`)
    - `POST /{id}/duplicate` (`{ title, keepPrices }`) → `201` `ShoppingListSummaryOutput` (`400`, `404`)
    - `POST /{id}/clear-purchased` → `200` `{ removedCount }` (`404`, `422`)
    - `POST /{id}/uncheck-all` → `200` `{ updatedCount }` (`404`, `422`)
  - `ShoppingListItemResource` (`@Path("/api/v1/shopping-lists/{listId}/items")`):
    - `POST /` (`{ name, quantity?, unit?, section?, unitPrice?, notes? }`) → `201` `ShoppingListItemOutput` (`400`, `404`, `422`)
    - `PUT /{itemId}` (`{ name, quantity, unit, section?, unitPrice?, notes? }`) → `200` `ShoppingListItemOutput` (`400`, `404`, `422`)
    - `DELETE /{itemId}` → `204` (`404`, `422`)
    - `PATCH /{itemId}/purchased` (`{ purchased }`) → `200` `ShoppingListItemOutput` (`400`, `404`, `422`)

### Frontend Feature (`frontend/src/app/features/shopping/`)

- **Purpose**: Entregar navegação, telas responsivas, entrada rápida e regras puras testáveis para listas de compras.
- **Location**: `frontend/src/app/features/shopping/` e `frontend/src/app/core/models/shopping.models.ts`
- **Components & Services**:
  - `shopping-list.utils.ts`: constantes (`DEFAULT_SECTION_SUGGESTIONS`, `SHOPPING_ITEM_UNITS`, `UNIT_LABELS`), `computeItemSubtotal` (`BigInt` `HALF_UP`), `recomputeListSummary`, `buildSectionSuggestions`, `partitionAndGroupItems`, `formatQuantity`.
  - `ShoppingListsStoreService`: estado reativo via `signal`/`computed`, controle de concorrência por `listRequestSeq`/`detailRequestSeq`, `notFound` (`404`), `toggleItemPurchased` otimista com rollback e recarga automática em `422`.
  - `ShoppingListFormDialogComponent`: criar e editar lista (`title`, `notes`).
  - `DuplicateShoppingListDialogComponent`: duplicar lista (`title` pré-preenchido com `"<título> (cópia)"`, checkbox `"Manter preços"` marcado por padrão).
  - `ShoppingItemFormDialogComponent`: edição detalhada do item (`name`, `quantity`, `unit`, campo texto livre `"Seção / Grupo"` + chips clicáveis de sugestões rápidas e seções da lista, `unitPrice`, `notes`, preview ao vivo de `Subtotal = quantity × unitPrice` e botão excluir).
  - `ShoppingListsPageComponent`: visão `/shopping-lists` (abas `"Ativas"` / `"Concluídas"`, cards com progresso e totais, skeletons de carregamento, estados vazios, `"Nova lista"` -> navega para `/shopping-lists/:id`, `"Duplicar"`, `"Excluir"` com `<z-confirm-dialog>`).
  - `ShoppingListDetailPageComponent`: visão `/shopping-lists/:id` (cabeçalho + ações, banner somente leitura em `COMPLETED`, resumo com progresso + `No carrinho` + `Total da lista` + contagem de itens com preço, barra de adição rápida no topo com `Enter` mantendo foco, busca instantânea, lista plana ou agrupada por seção, grupo recolhível `"Comprados (N)"`, alvos de checkbox `>= 44x44px` no mobile, confirmação de conclusão com contagem de pendentes, ações `"Desmarcar todos"` / `"Limpar comprados"`, estado `404`).

---

## Data Models

### PostgreSQL Schema (`006-create-shopping-lists.sql`)

```mermaid
erDiagram
    shopping_lists ||--o{ shopping_list_items : "contains (ON DELETE CASCADE)"

    shopping_lists {
        uuid id PK
        varchar_120 title
        varchar_500 notes
        varchar_16 status "ACTIVE | COMPLETED"
        timestamptz completed_at "NULL iff ACTIVE"
        timestamptz created_at
        timestamptz updated_at
    }

    shopping_list_items {
        uuid id PK
        uuid shopping_list_id FK
        varchar_160 name
        numeric_8_3 quantity "> 0"
        varchar_16 unit "UN|KG|G|L|ML|PCT|CX|DZ|M|PAR"
        varchar_60 section "nullable free text"
        numeric_10_2 unit_price "nullable >= 0"
        boolean purchased
        varchar_300 notes
        timestamptz created_at
        timestamptz updated_at
    }
```

### TypeScript API Models (`frontend/src/app/core/models/shopping.models.ts`)

```typescript
export type ShoppingListStatus = 'ACTIVE' | 'COMPLETED';
export type ShoppingItemUnit = 'UN' | 'KG' | 'G' | 'L' | 'ML' | 'PCT' | 'CX' | 'DZ' | 'M' | 'PAR';

export interface ShoppingListSummary {
  id: string;
  title: string;
  notes: string | null;
  status: ShoppingListStatus;
  totalItemsCount: number;
  purchasedItemsCount: number;
  pricedItemsCount: number;
  cartTotal: number;
  estimatedTotal: number;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ShoppingListItem {
  id: string;
  shoppingListId: string;
  name: string;
  quantity: number;
  unit: ShoppingItemUnit;
  section: string | null;
  unitPrice: number | null;
  subtotal: number | null;
  purchased: boolean;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ShoppingListDetail extends ShoppingListSummary {
  items: ShoppingListItem[];
}
```

---

## Error Handling Strategy

| Error Scenario | Handling | User Impact |
| --- | --- | --- |
| Campo inválido (`title` vazio/`>120`, `quantity <= 0`, `unit` inválido, `section > 60`, `unitPrice < 0`, `notes` excedido) | `DomainValidationException` / Bean Validation → HTTP `400` `application/problem+json` com `errors[]` | Validação inline no formulário + toast de erro via `problemDetailInterceptor`. |
| Usuário sem sessão (`lumo_access` ausente/expirado) | `AuthRequestFilter` → HTTP `401` `application/problem+json` | `authInterceptor` tenta refresh e redireciona para `/login` se expirado. |
| Lista ou item inexistente (ou `itemId` não pertence a `listId`) | `ResourceNotFoundException` → HTTP `404` `application/problem+json` | Na página `/shopping-lists/:id`, exibe estado dedicado `"Lista não encontrada"` com botão para `/shopping-lists`. |
| Mutação em lista `COMPLETED` ou transição inválida (`complete` em `COMPLETED`, `reopen` em `ACTIVE`) | `BusinessRuleViolationException` → HTTP `422` `application/problem+json` | Toast explicativo; em toggle otimista, reverte checkbox/totais e recarrega detalhe da lista. |
| Falha de rede/timeout/5xx durante carregamento ou mutação | Bloco `try/finally` limpa flags de loading/submitting; toggle otimista reverte snapshot | UI nunca trava em loading nem mantém estado visual corrompido; exibe toast de erro. |

---

## Risks & Concerns

| Concern | Location (file:line) | Impact | Mitigation |
| --- | --- | --- | --- |
| Teste unitário existente valida array exato de rotas da sidebar | `frontend/src/app/core/layout/app-shell.component.spec.ts:51` | Adicionar `/shopping-lists` em `AppShellComponent.navItems` quebra o teste existente se não atualizado junto. | Atualizar `app-shell.component.spec.ts` na mesma task (`T17`) verificando a presença de `/shopping-lists`, rótulo `"Lista de Compras"` e tooltip no modo recolhido. |
| Teste de migração Liquibase valida tabelas do schema público | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/persistence/LiquibaseMigrationIT.java:19` | Novas tabelas/constraints/índices e ausência de FKs financeiras precisam de cobertura automatizada. | Adicionar método de teste em `LiquibaseMigrationIT` na `T1` validando `shopping_lists`, `shopping_list_items`, índices e zero FKs para tabelas financeiras. |
| Teste de proteção de auth enumera endpoints manualmente | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthProtectionIT.java:16` | Sem incluir `/api/v1/shopping-lists`, regressões no `AuthRequestFilter` passariam despercebidas. | Adicionar `"/api/v1/shopping-lists"` ao array `protectedPaths` em `AuthProtectionIT` na `T8`. |
| Precisão de ponto flutuante JS (IEEE-754) em `quantity × unitPrice` | `frontend/src/app/features/shopping/shopping-list.utils.ts` (new) | Quantidades decimais (`0.333 * 29.90`, `1.005`) podem divergir em `R$ 0,01` entre frontend otimista e backend `BigDecimal`. | Implementar `computeItemSubtotal` com aritmética inteira exata (`BigInt`) e arredondamento `HALF_UP` coberto por testes de borda (`T11`). |
| Respostas HTTP fora de ordem em troca rápida de abas ou navegação entre listas | `frontend/src/app/features/shopping/shopping-lists-store.service.ts` (new) | Resposta atrasada da aba `"Ativas"` poderia sobrescrever `"Concluídas"`. | Replicar o padrão de contadores `listRequestSeq`/`detailRequestSeq` de `BudgetsStoreService` e cobrir em teste unitário (`T12`). |
| Dessincronização se a lista for concluída em outra aba antes de um toggle | `frontend/src/app/features/shopping/shopping-lists-store.service.ts` (new) | Checkbox otimista ficaria marcado apesar da rejeição `422`. | Reverter snapshot em qualquer erro e recarregar `loadListDetail` quando o status HTTP for `422` (`T12`). |

---

## Tech Decisions (only non-obvious ones)

| Decision | Choice | Rationale |
| --- | --- | --- |
| Agregação de subtotais em PostgreSQL | `COALESCE(SUM(ROUND(i.quantity * i.unit_price, 2)), 0)` | Para `quantity > 0` e `unit_price >= 0`, `ROUND(numeric, 2)` no PostgreSQL arredonda `HALF_UP`, garantindo soma item-a-item idêntica ao `BigDecimal.HALF_UP` do domínio e à função `BigInt` do frontend. |
| Constraint SQL de consistência `status` × `completed_at` | `CHECK ((status = 'ACTIVE' AND completed_at IS NULL) OR (status = 'COMPLETED' AND completed_at IS NOT NULL))` | Impede estado inválido mesmo por consultas diretas ao banco, reforçando a invariante de domínio `SHOP-04`. |
| Desacoplamento de tipos no frontend | Novo arquivo `frontend/src/app/core/models/shopping.models.ts` | Evita inflar `api.models.ts` e preserva fronteira limpa entre domínio financeiro e listas de compras. |
| `section` livre sem tabela auxiliar | `VARCHAR(60) NULL` em `shopping_list_items` + sugestões em constante/computed na UI | Zero overhead de schema/CRUD para listas genéricas; agrupamento case-insensitive unifica `"quarto"` e `"Quarto"` sem alterar o texto salvo. |
