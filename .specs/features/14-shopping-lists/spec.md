# Shopping Lists Specification

**Status**: Approved
**Approved**: 2026-12-30 - user: "sim eu aprovo"

## Problem Statement

O Lumo organiza o planejamento financeiro mensal, mas ainda não oferece um espaço dedicado para montar e acompanhar listas de compras do dia a dia — seja uma compra de supermercado organizada por corredores ou uma lista genérica (casa, viagem, presentes, compras online, reforma ou farmácia). Hoje o usuário precisa alternar entre aplicativos de notas ou planilhas avulsas para listar itens, marcar o que já foi comprado e acompanhar o valor gasto. Esta feature entrega um módulo completo e independente de listas de compras no Lumo, focado em agilidade no celular e flexibilidade para qualquer tipo de lista, sem acoplamento com o orçamento mensal neste momento.

## Goals

- [ ] Permitir criar, editar, concluir, reabrir, duplicar e excluir múltiplas listas de compras independentes (`Ativas` e `Concluídas`), atendendo tanto supermercado quanto listas genéricas.
- [ ] Garantir entrada rápida de itens inline (pressionando `Enter` em sequência) e edição detalhada sob demanda (quantidade, unidade, seção/grupo opcional em texto livre com sugestões rápidas, preço unitário opcional e observação).
- [ ] Exibir progresso de itens comprados e totais dinâmicos em BRL (`No carrinho` e `Total da lista`) sem persistir totais em banco e sem vínculo com orçamentos.
- [ ] Entregar experiência responsiva desktop e mobile (`390x844` e `1280x800`) com exibição plana limpa quando nenhum item usa seção, agrupamento automático por seção quando usada, grupo recolhível `"Comprados"` e ações em lote (`Limpar comprados` e `Desmarcar todos`).

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
| --- | --- |
| Vínculo com `MonthlyBudget` ou geração automática de `Transaction` | Excluído explicitamente pelo usuário para esta entrega (*"Nesse momento sem vínculo com orçamento"*) |
| Integração com categorias financeiras ou beneficiários de `/catalog` | Listas de compras usam seções próprias opcionais por item e permanecem desacopladas do domínio financeiro |
| Tela/tabela separada de CRUD global de seções | Seções funcionam como texto livre opcional por item com sugestões rápidas, eliminando cadastro prévio |
| Cadastro separado de "Listas Modelo" (templates) | Coberto nesta entrega via ação de duplicar qualquer lista ativa ou concluída |
| Preço estimado e preço real separados por item | Usuário escolheu preço unitário único opcional por item |
| Sincronização em tempo real (WebSocket/SSE) ou modo offline/PWA | Fora do escopo desta entrega; operações seguem o modelo REST autenticado do Lumo |
| Isolamento multi-household por usuário | Segue o workspace único compartilhado atual do Lumo (`AD-011`) |

---

## Assumptions & Open Questions

Every ambiguity is resolved or recorded here - nothing is left silently unclear.

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Estrutura e ciclo de vida das listas | Múltiplas listas independentes (supermercado ou genéricas) com status `ACTIVE` e `COMPLETED`; listas `COMPLETED` são somente leitura (permitem Reabrir, Duplicar e Excluir) | Definido pelo usuário nas perguntas de produto para suportar qualquer tipo de lista e proteger o histórico contra cliques acidentais | y |
| Conclusão com itens pendentes | Permitida com confirmação informando a quantidade exata de itens ainda não comprados | Definido pelo usuário; itens em falta ou adiados não devem impedir encerrar a lista | y |
| Preços e cálculo de totais | `unitPrice` opcional (`>= 0`, BRL escala 2); `itemSubtotal = roundHalfUp(quantity * unitPrice, 2)`; `cartTotal` soma comprados com preço e `estimatedTotal` soma todos os itens com preço; modal exibe subtotal ao vivo | Definido pelo usuário e alinhado a `AD-004` (totais sempre dinâmicos, nunca persistidos) | y |
| Seções/grupos opcionais (supermercado e listas genéricas) | `section` opcional em texto livre (`1..60` chars, normalizado para `null` se vazio) com sugestões rápidas na UI (11 seções comuns de supermercado/farmácia + seções já usadas na lista); se nenhum item pendente tiver seção, exibe lista plana limpa sem cabeçalho; se `>= 1` item pendente tiver seção, agrupa case-insensitive e lista itens sem seção em `"Sem seção"` ao final dos pendentes | Definido pelo usuário para atender supermercado (1 toque) e listas genéricas (lista plana ou grupos próprios como `"Quarto"`, `"Viagem"`, `"Eletrônicos"`) sem rigidez | y |
| Duplicação de listas | Modal pré-preenchido com `<título> (cópia)` e checkbox `"Manter preços"` marcado por padrão; itens copiados sempre iniciam com `purchased = false` em lista `ACTIVE` | Definido pelo usuário para facilitar reutilização com referência de preço opcional | y |
| Ações em lote e reaproveitamento | `"Limpar comprados"`, `"Desmarcar todos"` (apenas em listas `ACTIVE`, com confirmação) e `"Duplicar"` (em listas `ACTIVE` e `COMPLETED`) | Definido pelo usuário na discussão de produto | y |
| Conjunto de unidades de medida (10) e quantidade | `UN` (un), `KG` (kg), `G` (g), `L` (L), `ML` (ml), `PCT` (pct), `CX` (cx), `DZ` (dz), `M` (m), `PAR` (par); padrão `UN`; `quantity` decimal `> 0` e `<= 99999.999` (até 3 casas decimais, padrão `1`) | Atende itens de mercado (`kg`, `L`, `pct`, `dz`) e listas genéricas (`un`, `m`, `par`, `cx`) com validação determinística | y |
| Sugestões rápidas padrão de seção (11) | `Hortifruti`, `Padaria`, `Açougue`, `Laticínios e Frios`, `Mercearia`, `Bebidas`, `Congelados`, `Limpeza`, `Higiene`, `Pet`, `Farmácia` (somadas às seções customizadas já usadas na própria lista) | Oferece atalho de 1 toque para compras de supermercado/farmácia mantendo entrada livre para qualquer lista genérica | y |
| Rótulo de navegação e rotas | Item `"Lista de Compras"` (`pi pi-shopping-cart`) no menu lateral e drawer mobile apontando para `/shopping-lists` e `/shopping-lists/:id` | Segue a convenção PT-BR e a estrutura de rotas de `AppShellComponent` (`/budgets`, `/budgets/:id`) | y |
| Nomes duplicados de listas e itens | Permitidos (ex.: duas listas `"Mercado"` ou dois itens `"Queijo"` com observações diferentes) | Evita bloqueios artificiais no uso cotidiano | y |
| Ordenação determinística | Listas `ACTIVE`: `updated_at DESC, created_at DESC`; listas `COMPLETED`: `completed_at DESC, updated_at DESC`; itens na lista plana, em cada seção e em `"Comprados"`: `created_at ASC, id ASC` | Garante ordem previsível entre recargas e testes automatizados | y |
| Navegação após criar ou duplicar lista | Redireciona automaticamente para `/shopping-lists/:id` da lista recém-criada | Permite começar a adicionar ou conferir itens imediatamente sem clique extra | y |
| Dimensões implícitas: limites, atomicidade, idempotência, auth, ciclo de vida, observabilidade e dependências externas | Validação estrita (`title` 1..120, `notes` <=500, `item.name` 1..160, `item.section` <=60, `item.notes` <=300, `unitPrice` >=0 e <=99999999.99); transações atômicas em duplicação/lote/exclusão em cascata; `PATCH .../purchased` explícito e idempotente; `clear-purchased`/`uncheck-all` idempotentes; auth via `AuthRequestFilter` (`AD-011`, rate limit N/A por ser instância privada); retenção até exclusão explícita (sem TTL); observabilidade N/A além de `ProblemDetailExceptionMapper` e `/q/health`; falhas de dependências externas N/A por não chamar APIs de terceiros | Varredura completa das 9 dimensões implícitas sem inventar requisitos fora do escopo | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Gerenciamento de Listas de Compras e Ciclo de Vida (Ativa / Concluída) ⭐ MVP

**User Story**: As a household user, I want to create, view, rename, complete, reopen, and delete multiple independent shopping lists (for supermarkets or any generic shopping purpose) so that I can organize separate shopping trips and keep a read-only history of completed purchases.

**Why P1**: Estabelece o agregado principal de listas, seu ciclo de vida `ACTIVE`/`COMPLETED` e o contrato REST base sem o qual nenhuma operação de compras existe.

**Acceptance Criteria**:

1. WHEN a client sends `POST /api/v1/shopping-lists` with a trimmed non-blank `title` (`1..120` chars) and optional `notes` (`<= 500` chars) THEN the backend SHALL persist a new `ShoppingList` with UUID and status `ACTIVE`, returning HTTP `201` with dynamic summary fields (`totalItemsCount: 0`, `purchasedItemsCount: 0`, `pricedItemsCount: 0`, `cartTotal: 0.00`, `estimatedTotal: 0.00`); IF `title` is missing, blank, or exceeds `120` chars, or `notes` exceeds `500` chars THEN the backend SHALL return HTTP `400` (`application/problem+json`) with field errors. (`SHOP-01`)
2. WHEN a client sends `GET /api/v1/shopping-lists` with optional `?status=ACTIVE|COMPLETED` THEN the backend SHALL return HTTP `200` with matching lists and dynamically aggregated counts and totals (`ACTIVE` ordered by `updatedAt DESC, createdAt DESC`; `COMPLETED` ordered by `completedAt DESC, updatedAt DESC`); WHEN a client sends `GET /api/v1/shopping-lists/{id}` THEN the backend SHALL return HTTP `200` with the list summary and all its items ordered by `createdAt ASC, id ASC`, or HTTP `404` (`application/problem+json`) if the list does not exist. (`SHOP-02`)
3. WHEN a client sends `PUT /api/v1/shopping-lists/{id}` for an `ACTIVE` list with valid `title` and optional `notes` THEN the backend SHALL update the list metadata and `updatedAt`, returning HTTP `200`; WHEN a client sends `DELETE /api/v1/shopping-lists/{id}` for an existing list in any status THEN the backend SHALL atomically delete the list and all its items, returning HTTP `204` (or HTTP `404` if missing). (`SHOP-03`)
4. WHEN a client sends `PATCH /api/v1/shopping-lists/{id}/complete` for an `ACTIVE` list THEN the backend SHALL transition its status to `COMPLETED` and set `completedAt` (even when unpurchased items remain), returning HTTP `200`; WHEN a client sends `PATCH /api/v1/shopping-lists/{id}/reopen` for a `COMPLETED` list THEN the backend SHALL transition its status to `ACTIVE` and clear `completedAt`, returning HTTP `200`; IF a transition is requested from an incompatible status (`complete` on `COMPLETED` or `reopen` on `ACTIVE`) THEN the backend SHALL return HTTP `422` (`application/problem+json`). (`SHOP-04`)
5. WHILE a `ShoppingList` has status `COMPLETED`, IF a client requests `PUT /api/v1/shopping-lists/{id}`, `POST .../items`, `PUT .../items/{itemId}`, `DELETE .../items/{itemId}`, `PATCH .../items/{itemId}/purchased`, `POST .../clear-purchased`, or `POST .../uncheck-all` THEN the backend SHALL reject the operation with HTTP `422` (`application/problem+json`) without modifying persisted state. (`SHOP-05`)

**Independent Test**: Executar testes de integração HTTP (RestAssured + Testcontainers PostgreSQL) cobrindo criação, listagem filtrada/ordenada, detalhe, edição, conclusão com itens pendentes, bloqueio `422` em modo somente leitura, reabertura e exclusão em cascata.

---

### P1: Itens da Lista, Marcação Idempotente, Cálculos Dinâmicos e Isolamento de Domínio ⭐ MVP

**User Story**: As a shopper preparing and executing any shopping list, I want to quickly add items with sensible defaults, optionally refine quantities, units, free-text or suggested sections, unit prices, and notes, and mark items as purchased while seeing accurate cart and list totals.

**Why P1**: Entrega o núcleo funcional de checklist e acompanhamento de gasto da compra sem acoplamento ao domínio de orçamentos.

**Acceptance Criteria**:

1. WHEN a client sends `POST /api/v1/shopping-lists/{listId}/items` on an `ACTIVE` list with a trimmed non-blank `name` (`1..160` chars) and omitted optional fields THEN the backend SHALL create the item with defaults `quantity: 1`, `unit: "UN"`, `section: null`, `unitPrice: null`, `notes: null`, `purchased: false` (permitting duplicate item names within the same list), update the list's `updatedAt`, and return HTTP `201`; IF `name` is blank/`> 160` chars, `quantity <= 0` or `> 99999.999`, `unit` is invalid, `section` trimmed length exceeds `60` chars, `unitPrice < 0` or `> 99999999.99`, or `notes > 300` chars THEN the backend SHALL return HTTP `400` (`application/problem+json`). (`SHOP-06`)
2. WHEN a client sends `PUT /api/v1/shopping-lists/{listId}/items/{itemId}` on an `ACTIVE` list with valid `name`, `quantity`, `unit` (`UN|KG|G|L|ML|PCT|CX|DZ|M|PAR`), optional free-text `section` (trimmed `<= 60` chars, blank normalized to `null`), optional `unitPrice` (`>= 0`, BRL scale 2), and optional `notes` (`<= 300` chars) THEN the backend SHALL persist the updated item and return HTTP `200`; WHEN a client sends `DELETE /api/v1/shopping-lists/{listId}/items/{itemId}` on an `ACTIVE` list THEN the backend SHALL remove the item and return HTTP `204` (or `404` if list/item does not exist or does not belong to `listId`). (`SHOP-07`)
3. WHEN a client sends `PATCH /api/v1/shopping-lists/{listId}/items/{itemId}/purchased` on an `ACTIVE` list with `{ "purchased": true }` or `{ "purchased": false }` THEN the backend SHALL idempotently set the item's `purchased` flag, update `updatedAt`, and return HTTP `200` with the updated item (`404` if missing or belonging to another list). (`SHOP-08`)
4. The backend SHALL compute item `subtotal` as `roundHalfUp(quantity * unitPrice, 2)` in BRL whenever `unitPrice` is non-null (and `null` when `unitPrice` is null), compute list `cartTotal` as the sum of `subtotal` across items where `purchased == true` and `unitPrice != null`, compute `estimatedTotal` as the sum of `subtotal` across all items where `unitPrice != null`, and compute `totalItemsCount`, `purchasedItemsCount`, and `pricedItemsCount` dynamically without persisting total columns on `shopping_lists`. (`SHOP-09`)
5. The backend SHALL keep `io.github.tiaggofg.lumo.domain.shopping..` free of Quarkus, Jakarta, Hibernate, or Jackson imports (`AD-003`), introduce zero foreign keys or runtime dependencies on `monthly_budgets`, `transactions`, `recurring_transactions`, `categories`, or `beneficiaries`, and require valid authentication on every `/api/v1/shopping-lists/**` endpoint via `AuthRequestFilter` (returning HTTP `401` `application/problem+json` when unauthenticated). (`SHOP-10`)

**Independent Test**: Validar via testes unitários de domínio + `CleanArchitectureArchTest` + testes de integração REST o cálculo exato de subtotais decimais (`0.5 kg × R$ 39.90 = R$ 19.95`), seções livres e nulas, defaults na adição rápida, idempotência de `PATCH .../purchased`, bloqueio `401` sem sessão e ausência de vínculos com tabelas de orçamento.

---

### P1: Interface Responsiva de Listas de Compras (Desktop e Mobile) ⭐ MVP

**User Story**: As a user on my phone or desktop managing either a supermarket run or a generic shopping list, I want a dedicated Shopping Lists section in Lumo where I can switch between Active and Completed lists, add items rapidly with Enter, view unsectioned lists cleanly without redundant headers or optionally organize items into suggested/custom sections, check items off with one tap, and monitor totals comfortably.

**Why P1**: Entrega o fluxo visual completo (desktop e mobile) integrado à navegação e ao design system ZardUI do Lumo.

**Acceptance Criteria**:

1. The frontend SHALL expose `"Lista de Compras"` (`pi pi-shopping-cart`) in both desktop sidebar (including tooltip when collapsed) and mobile drawer pointing to `/shopping-lists` (protected by `authGuard`), where `/shopping-lists` renders `"Ativas"` (default) and `"Concluídas"` tabs, list cards displaying progress (`X de Y comprados`), `No carrinho` and `Total da lista` totals, loading placeholders, empty states, a `"Nova lista"` dialog that creates an `ACTIVE` list and navigates to `/shopping-lists/:id`, and a `"Excluir"` action gated by `<z-confirm-dialog>`. (`SHOP-11`)
2. WHILE viewing an `ACTIVE` list on `/shopping-lists/:id`, WHEN the user types an item name in the top inline quick-add bar and presses `Enter` (or clicks `"Adicionar"`) THEN the frontend SHALL submit `POST .../items`, append the created item, clear the name input, and keep focus on the input for sequential entry; WHEN the user taps/clicks an item row body THEN the frontend SHALL open the Edit Item dialog with name, quantity, unit, optional free-text `"Seção / Grupo"` field with one-tap suggestion chips (the 11 default supermarket/pharmacy presets plus any custom sections already used in the current list), unitPrice, notes, and a live preview of `Subtotal = quantity × unitPrice`. (`SHOP-12`)
3. WHEN `/shopping-lists/:id` renders pending (`purchased = false`) items and zero pending items have a non-null `section` THEN the frontend SHALL render pending items as a clean flat list ordered by `createdAt ASC, id ASC` with no section header; WHEN one or more pending items have a non-null `section` THEN the frontend SHALL group pending items by section (case-insensitive), ordering matching default presets in canonical order (`Hortifruti`, `Padaria`, `Açougue`, `Laticínios e Frios`, `Mercearia`, `Bebidas`, `Congelados`, `Limpeza`, `Higiene`, `Pet`, `Farmácia`), followed by custom sections in alphabetical (`pt-BR`) order, followed by unsectioned pending items under `"Sem seção"`, hiding empty groups and preserving `createdAt ASC, id ASC` order within each group, while supporting instant search filtering by item name, section, or notes without altering full-list totals. (`SHOP-13`)
4. WHEN a list contains purchased (`purchased = true`) items THEN `/shopping-lists/:id` SHALL display them in a collapsible `"Comprados (N)"` section at the bottom with muted struck-through styling; WHEN the user activates an item's checkbox (`>= 44x44px` hit target on mobile) on an `ACTIVE` list THEN the frontend SHALL immediately toggle the item's visual state, send `PATCH .../purchased`, update progress and monetary totals (`No carrinho`, `Total da lista`, and priced-items count indicator), and revert the visual state with an error toast if the request fails. (`SHOP-14`)
5. WHEN the user clicks `"Concluir lista"` on an `ACTIVE` list with `>= 1` unpurchased items THEN `/shopping-lists/:id` SHALL open `<z-confirm-dialog>` displaying the exact count of unpurchased items before calling `PATCH .../complete`; WHILE viewing a `COMPLETED` list, `/shopping-lists/:id` SHALL display a read-only banner (`"Lista concluída — somente leitura"`), hide/disable quick-add and item mutation controls, offer `"Reabrir lista"`, `"Duplicar"`, and `"Excluir lista"`, and render cleanly at desktop (`1280x800`) and mobile (`390x844`) viewports in Light and Dark modes with zero horizontal overflow. (`SHOP-15`)

**Independent Test**: Executar fluxo E2E via Playwright em `1280x800` e `390x844`: testar uma lista genérica sem seções (confirmando exibição plana sem cabeçalho `"Outros"`/`"Sem seção"`), adicionar uma seção customizada (ex.: `"Quarto"`) e uma sugestão rápida (ex.: `"Hortifruti"`) confirmando agrupamento automático e reutilização da seção customizada nas sugestões, marcar itens como comprados conferindo `No carrinho` e `Total da lista`, concluir com itens pendentes verificando a confirmação e validar o modo somente leitura + reabertura.

---

### P2: Ações de Reaproveitamento e Pós-Compra (Duplicar, Limpar Comprados e Desmarcar Todos)

**User Story**: As a user who repeats similar shopping trips or checklists, I want to duplicate any existing list (choosing whether to keep previous prices), clear already-purchased items, or uncheck all items at once so that I do not have to retype recurring lists from scratch.

**Why P2**: Multiplica a produtividade no uso recorrente sem bloquear o ciclo central de criação e compra do P1.

**Acceptance Criteria**:

1. WHEN a client sends `POST /api/v1/shopping-lists/{id}/duplicate` for an existing `ACTIVE` or `COMPLETED` list with valid `title` (`1..120` chars) and boolean `keepPrices` THEN the backend SHALL atomically create a new `ACTIVE` list copying all source items with `purchased: false`, preserving `name`, `quantity`, `unit`, `section` (preset or custom), and `notes`, copying `unitPrice` only when `keepPrices` is `true` (setting `unitPrice: null` when `false`), and returning HTTP `201` with the created list summary (or `400`/`404` on invalid title or missing source list). (`SHOP-16`)
2. WHEN a client sends `POST /api/v1/shopping-lists/{id}/clear-purchased` on an `ACTIVE` list THEN the backend SHALL atomically delete all items with `purchased == true`, update the list's `updatedAt`, and return HTTP `200` with `{ "removedCount": N }` (succeeding with `removedCount: 0` when no items are purchased; returning `422` when `COMPLETED` and `404` when missing). (`SHOP-17`)
3. WHEN a client sends `POST /api/v1/shopping-lists/{id}/uncheck-all` on an `ACTIVE` list THEN the backend SHALL atomically set `purchased = false` on all items of the list, update the list's `updatedAt`, and return HTTP `200` with `{ "updatedCount": N }` (succeeding with `updatedCount: 0` when all items are already unchecked; returning `422` when `COMPLETED` and `404` when missing). (`SHOP-18`)
4. WHEN the user clicks `"Duplicar"` on any list card (`/shopping-lists`) or list detail (`/shopping-lists/:id`) THEN the frontend SHALL open a modal pre-filled with `"<título> (cópia)"` and checkbox `"Manter preços"` checked by default, and upon confirmation navigate to `/shopping-lists/:id` of the new list; WHILE viewing an `ACTIVE` list with `purchasedItemsCount > 0`, `/shopping-lists/:id` SHALL offer `"Limpar comprados"` and `"Desmarcar todos"`, each gated by `<z-confirm-dialog>` before invoking its endpoint and refreshing the list. (`SHOP-19`)

**Independent Test**: Testar via integração HTTP e Playwright a duplicação de uma lista concluída com `keepPrices: true` e `keepPrices: false` (conferindo itens desmarcados, seções preservadas e preços preservados/zerados), `"Desmarcar todos"` e `"Limpar comprados"` com diálogo de confirmação.

---

## Edge Cases

- IF a client navigates directly to `/shopping-lists/{unknownId}` and `GET /api/v1/shopping-lists/{unknownId}` returns HTTP `404` THEN the frontend SHALL display a clear not-found state with a button back to `/shopping-lists` instead of leaving an infinite loading state.
- IF an API request fails (`4xx`, `5xx`, or network timeout) during list loading, item creation, checkbox toggle, or batch action THEN the frontend SHALL clear the pending loading/submitting state, display an error toast via `problemDetailInterceptor`/`ZToastService`, and revert any optimistic checkbox state without corrupting the displayed list.
- IF the user switches rapidly between `"Ativas"` and `"Concluídas"` tabs or navigates between different list IDs while prior HTTP requests are still in flight THEN the frontend SHALL discard stale out-of-order responses so older data never overwrites the active view.
- IF a user enters the same custom section with different letter casing on two items (e.g., `"quarto"` and `"Quarto"`) THEN the frontend SHALL group them under a single section header (case-insensitive) instead of rendering duplicate groups.
- IF a user submits `POST /api/v1/shopping-lists/{id}/duplicate` on a list containing `0` items THEN the backend SHALL create an empty `ACTIVE` list with HTTP `201` without error.
- IF a user enters decimal quantities (e.g., `0.333 kg` at `R$ 29.90`) THEN the backend and frontend SHALL round each item's subtotal using `HALF_UP` to 2 decimal places (`R$ 9.96`) and sum the rounded item subtotals to guarantee identical `cartTotal` and `estimatedTotal` across API and UI.
- WHEN an `ACTIVE` list has `0` items and the user clicks `"Concluir lista"` THEN the frontend SHALL confirm completion without displaying a pending-items warning count and transition the list to `COMPLETED`.

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| SHOP-01 | P1: Gerenciamento de Listas de Compras e Ciclo de Vida | Tasks | In Tasks |
| SHOP-02 | P1: Gerenciamento de Listas de Compras e Ciclo de Vida | Tasks | In Tasks |
| SHOP-03 | P1: Gerenciamento de Listas de Compras e Ciclo de Vida | Tasks | In Tasks |
| SHOP-04 | P1: Gerenciamento de Listas de Compras e Ciclo de Vida | Tasks | In Tasks |
| SHOP-05 | P1: Gerenciamento de Listas de Compras e Ciclo de Vida | Tasks | In Tasks |
| SHOP-06 | P1: Itens da Lista, Marcação Idempotente, Cálculos e Isolamento | Tasks | In Tasks |
| SHOP-07 | P1: Itens da Lista, Marcação Idempotente, Cálculos e Isolamento | Tasks | In Tasks |
| SHOP-08 | P1: Itens da Lista, Marcação Idempotente, Cálculos e Isolamento | Tasks | In Tasks |
| SHOP-09 | P1: Itens da Lista, Marcação Idempotente, Cálculos e Isolamento | Tasks | In Tasks |
| SHOP-10 | P1: Itens da Lista, Marcação Idempotente, Cálculos e Isolamento | Tasks | In Tasks |
| SHOP-11 | P1: Interface Responsiva de Listas de Compras | Tasks | In Tasks |
| SHOP-12 | P1: Interface Responsiva de Listas de Compras | Tasks | In Tasks |
| SHOP-13 | P1: Interface Responsiva de Listas de Compras | Tasks | In Tasks |
| SHOP-14 | P1: Interface Responsiva de Listas de Compras | Tasks | In Tasks |
| SHOP-15 | P1: Interface Responsiva de Listas de Compras | Tasks | In Tasks |
| SHOP-16 | P2: Ações de Reaproveitamento e Pós-Compra | Tasks | In Tasks |
| SHOP-17 | P2: Ações de Reaproveitamento e Pós-Compra | Tasks | In Tasks |
| SHOP-18 | P2: Ações de Reaproveitamento e Pós-Compra | Tasks | In Tasks |
| SHOP-19 | P2: Ações de Reaproveitamento e Pós-Compra | Tasks | In Tasks |

**Coverage:** 19 total, 19 mapped to tasks, 0 unmapped

---

## Sources

- User request and product clarification session (`2026-12-29`) — captured in `.specs/features/14-shopping-lists/context.md`.
- Project architectural decisions in `.specs/STATE.md` (`AD-003`, `AD-004`, `AD-007`, `AD-009`, `AD-010`, `AD-011`).

---

## Success Criteria

- [ ] Usuário cria tanto uma lista de supermercado quanto uma lista genérica sem seções (exibida como lista plana limpa), adiciona 5+ itens em sequência via `Enter`, edita quantidade/seção (sugerida ou customizada)/preço e marca itens como comprados em menos de 1 minuto no mobile (`390x844`) sem scroll horizontal.
- [ ] `cartTotal` e `estimatedTotal` batem exatamente até o centavo entre backend e frontend para quantidades inteiras e decimais, sem persistir colunas de total em `shopping_lists`.
- [ ] Listas concluídas rejeitam qualquer mutação com HTTP `422` no backend e bloqueiam edição na UI, permitindo Reabrir, Duplicar (com/sem preços) e Excluir.
- [ ] Zero acoplamento de banco, domínio ou API entre `shopping_lists` e os domínios de orçamento/transações, validado por `CleanArchitectureArchTest` e suítes unitária, integração e Playwright.
