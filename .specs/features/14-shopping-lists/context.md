# Shopping Lists Context

**Gathered:** 2026-12-29
**Spec:** `.specs/features/14-shopping-lists/spec.md`
**Status:** Ready for tasks review

---

## Feature Boundary

Adicionar ao Lumo o módulo completo de **Listas de Compras** (backend Quarkus + PostgreSQL/Liquibase + frontend Angular/ZardUI responsivo), atendendo tanto listas de supermercado quanto **listas genéricas** (casa, viagem, presentes, compras online, reforma, farmácia etc.), com múltiplas listas independentes (`Ativa` e `Concluída`), adição rápida inline de itens, edição detalhada com preço unitário opcional, campo opcional de seção/grupo (texto livre + sugestões rápidas) com exibição plana limpa ou agrupada automaticamente, cálculo dinâmico de totais (`No carrinho` e `Total da lista`) e ações de reaproveitamento (`Duplicar`, `Limpar comprados` e `Desmarcar todos`) — **estritamente sem vínculo com `MonthlyBudget` ou `Transaction` nesta entrega**.

---

## Implementation Decisions

### Estrutura e Ciclo de Vida das Listas

- Múltiplas listas independentes com dois estados: **Ativa** (`ACTIVE`) e **Concluída** (`COMPLETED`) — escolha do usuário: *"Múltiplas listas com status Ativa e Concluída (histórico e opção de duplicar)"*.
- Listas devem atender tanto supermercado quanto **listas genéricas** (ex.: casa, viagem, presentes, compras online) — pedido do usuário: *"Também quero poder criar listas mais genéricas, que não necessarimente são supermercado"*.
- Listas com status **Concluída** ficam **somente leitura** (protege o histórico contra cliques acidentais), permitindo apenas visualizar, **Reabrir**, **Duplicar** e **Excluir** — escolha do usuário: *"Somente leitura (protege o histórico contra cliques acidentais), com ações de Reabrir, Duplicar e Excluir"*.
- Concluir uma lista ainda com itens não marcados é permitido, mas exibe confirmação informando a quantidade exata de itens pendentes — escolha do usuário: *"Permitir concluir mesmo com itens pendentes, exibindo confirmação com a quantidade de itens ainda não comprados"*.

### Preços e Totais

- Preço unitário **opcional** por item (BRL), exibindo dois totalizadores dinâmicos na lista: **No carrinho** (soma dos subtotais dos itens marcados como comprados que possuem preço) e **Total da lista** (soma dos subtotais de todos os itens com preço) — escolha do usuário: *"Preço unitário opcional por item, exibindo subtotal no carrinho e total da lista"*.
- Sem vínculo com orçamentos mensais, lançamentos ou categorias financeiras nesta entrega — pedido explícito do usuário: *"Nesse momento sem vínculo com orçamento"*.

### Organização e Agrupamento de Itens (Supermercado e Listas Genéricas)

- Campo **`section` opcional em texto livre** (`<= 60` caracteres) com **sugestões rápidas** na UI (11 seções comuns de supermercado/farmácia: `Hortifruti`, `Padaria`, `Açougue`, `Laticínios e Frios`, `Mercearia`, `Bebidas`, `Congelados`, `Limpeza`, `Higiene`, `Pet`, `Farmácia` + quaisquer seções customizadas já usadas na própria lista) — escolha do usuário: *"Seção opcional com texto livre + sugestões rápidas (seções de mercado e seções já usadas na lista); se nenhum item tiver seção, exibe lista plana limpa sem cabeçalho 'Outros'"*.
- **Exibição plana vs. agrupada automática**: quando **nenhum** item pendente tiver seção preenchida, a lista exibe os itens pendentes de forma plana sem cabeçalho de seção; quando **1 ou mais** itens pendentes tiverem seção, agrupa automaticamente por seção (agrupamento case-insensitive) e coloca itens pendentes sem seção sob `"Sem seção"` ao final dos pendentes. Itens marcados como comprados sempre vão para o grupo recolhível `"Comprados (N)"` no final.

### Adição Rápida e Edição de Itens (Mobile & Desktop)

- **Adição rápida inline** por nome (pressionar `Enter` ou clicar em adicionar lança vários itens em sequência sem abrir modal) combinada com **edição detalhada ao tocar/clicar no item** (quantidade, unidade, seção/grupo opcional com sugestões rápidas + texto livre, preço unitário e observação) — escolha do usuário: *"Adição rápida inline por nome (Enter para lançar vários em sequência) + edição detalhada ao tocar no item (qtd, unidade, seção, preço, observação)"*.

### Reaproveitamento e Ações Pós-Compra

- Suportar **Limpar comprados**, **Desmarcar todos os itens** e **Duplicar uma lista existente** — escolha do usuário: *"Limpar comprados, desmarcar todos os itens e duplicar uma lista existente"*.
- Ao duplicar uma lista, abrir modal permitindo editar o título e escolher via checkbox **"Manter preços"** (marcado por padrão), com todos os itens da cópia iniciando desmarcados em status `Ativa` — escolha do usuário: *"Deixar o usuário escolher no modal de duplicação (título + checkbox 'Manter preços' marcado por padrão; itens sempre vêm desmarcados)"*.

### Agent's Discretion

- Conjunto de 10 unidades de medida (`un`, `kg`, `g`, `L`, `ml`, `pct`, `cx`, `dz`, `m`, `par`), 11 sugestões rápidas padrão de seção (mais seções já usadas na lista), limite de 60 caracteres para `section`, rota `/shopping-lists` com rótulo `"Lista de Compras"`, ordenação determinística de listas e itens, permissão de nomes duplicados e redirecionamento imediato para o detalhe ao criar/duplicar uma lista (registrados na tabela de Assumptions da `spec.md` para revisão).

### Declined / Undiscussed Gray Areas → Assumptions

- Nenhuma área foi recusada pelo usuário; todos os defaults complementares de baixo impacto e a varredura de dimensões implícitas estão registrados em `spec.md` (`## Assumptions & Open Questions`).

---

## Specific References

- Segue o design system ZardUI + Tailwind v4 (`AD-009`, `AD-010`), Clean Architecture + DDD (`AD-003`), totais dinâmicos sem persistência (`AD-004`), contrato HTTP `/api/v1` com erros RFC 9457 (`AD-007`) e autenticação/workspace compartilhado existente (`AD-011`).

---

## Deferred Ideas

- Vínculo entre Lista de Compras concluída e `MonthlyBudget` / criação de `Transaction` de despesa (solicitado para ficar fora deste momento).
- Gestão global/CRUD dedicado de seções ou templates de listas ("Listas Modelo").
- Dois preços distintos por item (preço estimado vs. preço real pago no caixa).
- Compartilhamento/permissões multi-household por lista (aguarda evolução multi-tenant de `AD-011`).
- Links opcionais (URL de loja/produto) nos itens da lista de compras.
