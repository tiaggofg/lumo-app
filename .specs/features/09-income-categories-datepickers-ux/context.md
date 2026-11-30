# 09 - Receitas (Categorias e Origem), Date/Month Pickers ZardUI e Botão Voltar — Context

**Gathered:** 2026-11-29
**Spec:** `.specs/features/09-income-categories-datepickers-ux/spec.md`
**Status:** Ready for spec approval

---

## Feature Boundary

Esta feature entrega quatro melhorias coordenadas no Lumo:
1. Correção do bug de seleção e filtragem de categorias de **Receita** (Lançamentos, Recorrências e detalhe de orçamento) + categoria padrão `Reembolso / Rateio` para receitas compartilhadas.
2. Contextualização de **Origem / Pagador** para receitas reaproveitando o catálogo unificado de pessoas/entidades (`Beneficiary`), permitindo registrar de quem vem uma receita (ex.: parte da Netflix paga pela irmã) em lançamentos manuais e recorrentes.
3. Criação de componentes próprios ZardUI `<z-date-picker>` e `<z-month-picker>` (100% independentes do sistema operacional/navegador) substituindo todos os inputs nativos `type="date"` e `type="month"` da aplicação.
4. Reposicionamento do botão **Voltar** na página de detalhe do orçamento para o lado direito do último botão de ação (`Novo Lançamento`).

---

## Implementation Decisions

### 1. Origem / Pagador em Receitas
- **Decisão do usuário**: Modelo unificado e contextual — usar o mesmo cadastro de pessoas/entidades (`Beneficiary` no backend, sem quebrar API nem duplicar cadastros) e adaptar rótulos conforme o tipo do lançamento:
  - Em **Despesa (`EXPENSE`)**: rótulo `Beneficiário`.
  - Em **Receita (`INCOME`)**: rótulo `Origem / Pagador` (ex.: exibido como `De: Irmã` na tabela e cards do orçamento).
  - Em **Cadastros**: seção renomeada para `Beneficiários e Origens` com copy explicando que serve tanto para destinatários de despesas quanto para pagadores/origens de receitas.
  - Funciona de forma consistente em **Lançamentos** e **Recorrências**.

### 2. Componentes Próprios de Data e Mês (ZardUI)
- **Decisão do usuário**: Substituir **todos** os inputs nativos de data/mês do app:
  - `<z-date-picker>` (formato interno `YYYY-MM-DD`, exibição `dd/MM/yyyy` em PT-BR) no campo de Vencimento em `TransactionFormDrawerComponent`.
  - `<z-month-picker>` (formato interno `YYYY-MM`, exibição `Mês Ano` em PT-BR) em Novo Orçamento (`BudgetListPageComponent`) e em Mês de início / Mês de término nas Recorrências (`RecurrencesPageComponent`).

### 3. Categorias de Receita
- **Decisão do usuário**:
  - Corrigir o bug de reatividade de Signals em `TransactionFormDrawerComponent` e `RecurrencesPageComponent` (onde `form.type` não era signal e impedia `availableCategories` e `statusOptions` de atualizarem ao alternar para `Receita`).
  - Filtrar o dropdown de filtro de categoria na página de detalhe do orçamento de acordo com a aba ativa (`Receitas` / `Despesas` / `Todos`).
  - Adicionar categoria padrão `Reembolso / Rateio` (`INCOME`) via migration Liquibase idempotente (`004-seed-reimbursement-category.sql`).

### 4. Botão Voltar na Página de Orçamento
- **Decisão do usuário**:
  - Mover `budget-back-btn` para o container de ações (`budget-header-actions`), posicionado imediatamente à direita do último botão de ação (`Novo Lançamento`).
  - **Desktop (`>= 640px`)**: botão discreto (estilo outline/ghost com borda sutil) com ícone `pi-arrow-left` + texto `"Voltar"`, alinhado à altura dos demais botões de ação.
  - **Mobile (`< 640px`)**: botão compacto apenas com ícone `pi-arrow-left` à direita do botão `"Novo"`, na mesma linha da barra de ações (sem quebrar em duas linhas).

### Agent's Discretion
- Detalhes visuais internos dos popovers `<z-date-picker>` e `<z-month-picker>` (mesma linguagem visual, tokens Tailwind, dark mode e posicionamento viewport-aware `fixed z-[70]` já adotados em `z-select`).
- Cor e ícone padrão da categoria seed `Reembolso / Rateio` (cor da paleta não-verde do Lumo, ex.: `#0EA5E9` / `pi pi-users` ou `pi pi-replay`).

### Declined / Undiscussed Gray Areas → Assumptions
- Nenhum item recusado; todas as 4 decisões foram respondidas explicitamente pelo usuário.

---

## Specific References

- Caso de uso citado pelo usuário: *"minha irmã paga uma parte da Netflix mensal e queria incluir isso no orçamento como vindo dela para mim"* — deve ser possível cadastrar `Irmã` em Cadastros (`Beneficiários e Origens`), criar um lançamento ou recorrência do tipo `Receita`, escolher categoria `Reembolso / Rateio`, selecionar `Origem / Pagador = Irmã`, e visualizar `De: Irmã` na listagem do orçamento.

---

## Deferred Ideas

- Campo separado simultâneo de `Origem` + `Beneficiário` no mesmo lançamento (descartado pelo usuário em favor do modelo unificado contextual).
- Filtro dedicado de origem vs. beneficiário no Dashboard analítico (mantém compatibilidade atual do gráfico de beneficiários/origens).
