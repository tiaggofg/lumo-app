# ADR-0015 — Módulo Independente de Listas de Compras

- **Status**: Accepted
- **Date**: 2026-12-30
- **Scope**: Projeto inteiro (`backend/`, `frontend/`, `docs/`)

## Contexto

O Lumo organiza orçamentos mensais, mas os usuários também precisavam de um espaço dedicado para listas de compras do dia a dia (supermercado ou listas genéricas), sem acoplamento com `MonthlyBudget`, `Transaction`, `Category` ou `Beneficiary` nesta entrega.

## Decisão

Criar o módulo `shopping` como bounded context independente:

- **Backend**: dois Aggregate Roots puros (`ShoppingList` e `ShoppingListItem`) em `io.github.tiaggofg.lumo.domain.shopping`, sem imports de frameworks nem dependências para `domain.{budget,transaction,recurrence,catalog}` (verificado por `CleanArchitectureArchTest`).
- **Persistência**: migration `006-create-shopping-lists.sql` com `shopping_lists` e `shopping_list_items` (`ON DELETE CASCADE`), zero chaves estrangeiras para tabelas financeiras e zero colunas de total persistidas.
- **Read Model**: agregação SQL dinâmica de contagens, `cartTotal` e `estimatedTotal` usando `SUM(ROUND(quantity * unit_price, 2))` (`HALF_UP`), replicada no frontend via `BigInt` (`computeItemSubtotal`) para evitar divergência IEEE-754.
- **Seções livres**: `section` nullable (`VARCHAR(60)`) sem tabela global de CRUD; a UI exibe lista plana quando nenhum item pendente usa seção e agrupa case-insensitive quando ao menos um item pendente usa seção (11 presets + seções customizadas da lista + `"Sem seção"`).
- **Ciclo de vida e segurança**: rotas `/api/v1/shopping-lists/**` protegidas por `AuthRequestFilter` (`AD-011`); listas `COMPLETED` rejeitam mutações com HTTP `422` (`application/problem+json`).

## Consequências

- Zero risco de dessincronização de totais ou impacto colateral no orçamento mensal.
- Reuso ágil de listas via duplicação com preservação opcional de preços (`keepPrices`).
- Eventual integração futura com `MonthlyBudget`/`Transaction` exigirá nova decisão arquitetural.
