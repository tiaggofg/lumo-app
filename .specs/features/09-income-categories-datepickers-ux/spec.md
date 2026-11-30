# Receitas (Categorias e Origem), Date/Month Pickers ZardUI e Botão Voltar Specification

**Status**: Approved
**Approved**: 2026-11-29 - user: "está aprovado"

## Problem Statement

Ao criar ou editar uma receita em Lançamentos ou Recorrências, o formulário mantém a lista de categorias travada nas categorias de Despesa (por falta de reatividade via Signal em `form.type`) e exibe o rótulo genérico "Beneficiário", impedindo que o usuário classifique receitas corretamente ou registre de quem o valor está vindo (por exemplo, um rateio mensal de Netflix pago pela irmã). Além disso, os campos de data e mês do app dependem de inputs nativos do navegador/sistema operacional (`type="date"` e `type="month"`), gerando experiência inconsistente entre dispositivos, e o botão de voltar na página de detalhe do orçamento está acoplado ao título em vez de alinhado à direita do último botão de ação.

## Goals

- [ ] Permitir selecionar e filtrar categorias de `INCOME` sem falhas em Lançamentos, Recorrências e Detalhe do Orçamento, incluindo a categoria padrão `Reembolso / Rateio`.
- [ ] Permitir identificar claramente de quem vem uma receita (`Origem / Pagador`) em Lançamentos, Recorrências e listagem do Orçamento reaproveitando o catálogo unificado de `Beneficiários e Origens`.
- [ ] Eliminar 100% dos inputs nativos `type="date"` e `type="month"` da aplicação com componentes ZardUI próprios (`<z-date-picker>` e `<z-month-picker>`).
- [ ] Reposicionar o botão `Voltar` na página de detalhe do orçamento à direita do último botão de ação (`Novo Lançamento`) com layout responsivo consistente em desktop e mobile.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
| --- | --- |
| Dois campos simultâneos (`payerId` e `beneficiaryId`) na mesma transação | Usuário escolheu o modelo unificado contextual reaproveitando `beneficiaryId`. |
| Mudança de nome de tabela/coluna (`beneficiaries` / `beneficiary_id`) ou quebra de contrato da API `/api/v1` | Preserva 100% de compatibilidade com dados existentes e contratos atuais. |
| Seleção de intervalo de datas (date range picker) ou seleção de horário (time picker) | Não há campos de intervalo ou horário no Lumo. |
| Novos gráficos de receita por categoria/origem no Dashboard | Fora do escopo imediato das correções solicitadas. |

---

## Assumptions & Open Questions

Every ambiguity is resolved or recorded here - nothing is left silently unclear.

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Modelagem de "de onde vem a receita" | Modelo unificado contextual reutilizando `beneficiaryId` (rótulo `Origem / Pagador` em `INCOME` e `Beneficiário` em `EXPENSE`, exibindo `De: <nome>` em receitas) | Decisão explícita do usuário na discussão; evita duplicar cadastros e mantém compatibilidade com Recorrências e API | y |
| Escopo dos pickers próprios de data/mês | `<z-date-picker>` em Lançamentos e `<z-month-picker>` em Novo Orçamento e Recorrências (`startMonth` e `endMonth`), removendo 100% dos inputs nativos | Decisão explícita do usuário para padronizar toda a aplicação | y |
| Categoria padrão para rateios/reembolsos | Migration Liquibase idempotente (`004-seed-reimbursement-category.sql`) inserindo `Reembolso / Rateio` (`INCOME`, `#0EA5E9`, `pi pi-users`) com `ON CONFLICT DO NOTHING` | Decisão explícita do usuário; idempotência garante segurança em bancos já populados | y |
| Estilo e posição do botão Voltar no orçamento | À direita de `Novo Lançamento` em `budget-header-actions`; desktop com ícone + `"Voltar"` (outline/ghost); mobile com ícone compacto `pi-arrow-left` na mesma linha | Decisão explícita do usuário; mantém ergonomia sem quebra de linha no mobile | y |
| Idioma e formato de exibição dos pickers | Exibição em PT-BR (`dd/MM/yyyy` no `<z-date-picker>` e `Mês Ano` capitalizado no `<z-month-picker>`), mantendo `ngModel` nos formatos ISO `YYYY-MM-DD` e `YYYY-MM` | Mantém contrato da API REST inalterado e experiência natural em português | y |
| Dimensões implícitas (auth, concorrência, chamadas externas, rate limits, lifecycle) | N/A para este escopo: não cria novos endpoints nem altera fluxo de autenticação ou concorrência; validação de entrada nos pickers garante apenas datas/meses válidos no formato ISO e a migration de seed é idempotente | Escopo predominantemente de UI/UX + 1 changeset SQL idempotente | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Categorias de Receita Funcionais e Categoria Reembolso / Rateio ⭐ MVP

**User Story**: Como usuário do Lumo, quero que ao escolher o tipo "Receita" em Lançamentos ou Recorrências sejam exibidas imediatamente as categorias de Receita (incluindo "Reembolso / Rateio") para classificar entradas como salário, renda extra ou rateio de assinaturas sem erro.

**Why P1**: Hoje existe um bug que impede a seleção de categorias de Receita ao alternar o tipo no formulário, bloqueando o fluxo básico de registro de receitas.

**Acceptance Criteria**:

1. WHEN o usuário altera o campo `Tipo` de `Despesa` para `Receita` no modal de Lançamento (`TransactionFormDrawerComponent`) THEN the system SHALL atualizar imediatamente o seletor `Categoria` para listar apenas categorias ativas do tipo `INCOME`, limpar a categoria selecionada anteriormente e atualizar a opção de status `SETTLED` para `"Recebido"`.
2. WHEN o usuário altera o campo `Tipo` de `Receita` para `Despesa` no modal de Lançamento THEN the system SHALL atualizar imediatamente o seletor `Categoria` para listar apenas categorias ativas do tipo `EXPENSE`, limpar a categoria selecionada anteriormente e atualizar a opção de status `SETTLED` para `"Pago"`.
3. WHEN o usuário altera o campo `Tipo` no modal de Recorrência (`RecurrencesPageComponent`) THEN the system SHALL atualizar imediatamente o seletor `Categoria` para listar apenas categorias ativas do tipo correspondente (`INCOME` ou `EXPENSE`) e limpar qualquer categoria incompatível selecionada anteriormente.
4. WHILE a aba `Receitas` ou `Despesas` estiver ativa na página de detalhe do orçamento (`BudgetDetailPageComponent`) THEN the system SHALL filtrar as opções do dropdown de filtro `Categoria` para exibir apenas categorias do tipo da aba selecionada (ou todas as categorias quando a aba `Todos` estiver ativa) e limpar o filtro `categoryId` caso a categoria filtrada não pertença à nova aba.
5. WHEN as migrations Liquibase são executadas em um banco novo ou existente THEN the system SHALL garantir de forma idempotente (`ON CONFLICT DO NOTHING`) a existência da categoria `Reembolso / Rateio` do tipo `INCOME` ativa no catálogo.

**Independent Test**: Abrir um orçamento, clicar em "Novo Lançamento", trocar Tipo para "Receita", verificar que o dropdown Categoria lista "Salário", "Renda Extra", "Reembolso / Rateio" e "Outros" (sem categorias de Despesa) e salvar o lançamento com sucesso.

---

### P1: Origem / Pagador Contextual em Receitas ⭐ MVP

**User Story**: Como usuário do Lumo, quero indicar de quem está vindo uma receita (por exemplo, minha irmã pagando metade da Netflix) tanto em lançamentos avulsos quanto recorrentes, e ver essa origem claramente na listagem do orçamento.

**Why P1**: Resolve diretamente a dor principal relatada pelo usuário para receitas vindas de terceiros/familiares.

**Acceptance Criteria**:

1. WHILE o tipo selecionado no formulário de Lançamento ou de Recorrência for `INCOME` THEN the system SHALL exibir o rótulo `"Origem / Pagador"` (com placeholder `"De quem vem?"` e busca `"Buscar origem..."`) para o campo `beneficiaryId`.
2. WHILE o tipo selecionado no formulário de Lançamento ou de Recorrência for `EXPENSE` THEN the system SHALL exibir o rótulo `"Beneficiário"` (com placeholder `"Selecione"` e busca `"Buscar beneficiário..."`) para o campo `beneficiaryId`.
3. WHEN um lançamento do tipo `INCOME` possui `beneficiaryName` preenchido THEN the system SHALL exibir `"De: <beneficiaryName>"` na tabela desktop e nos cards mobile da página de detalhe do orçamento.
4. WHILE a aba `Receitas` estiver ativa na página de detalhe do orçamento THEN the system SHALL exibir o placeholder `"Origem / Pagador"` no filtro de pessoa; WHILE a aba `Despesas` estiver ativa THEN the system SHALL exibir `"Beneficiário"`; WHILE a aba `Todos` estiver ativa THEN the system SHALL exibir `"Origem / Beneficiário"`.
5. WHEN o usuário acessa a página de Cadastros (`CatalogPageComponent`) THEN the system SHALL exibir a aba `"Beneficiários e Origens"` com texto auxiliar deixando claro que o cadastro atende tanto destinatários de despesas quanto origens/pagadores de receitas.

**Independent Test**: Cadastrar "Irmã" em Cadastros → "Beneficiários e Origens", criar uma Recorrência ou Lançamento de Receita ("Rateio Netflix", categoria "Reembolso / Rateio", Origem / Pagador "Irmã") e verificar a exibição `"De: Irmã"` no orçamento.

---

### P1: Componentes Próprios ZardUI de Data e Mês (`<z-date-picker>` e `<z-month-picker>`) ⭐ MVP

**User Story**: Como usuário do Lumo, quero selecionar datas de vencimento e meses de competência usando um calendário/seletor próprio do app em vez dos inputs nativos do sistema operacional, garantindo a mesma experiência visual e funcional em qualquer navegador ou dispositivo.

**Why P1**: Elimina inconsistências entre Chrome, Firefox, Safari, Linux e mobile nos formulários centrais do app (Novo Orçamento, Lançamentos e Recorrências).

**Acceptance Criteria**:

1. The system SHALL disponibilizar o componente reutilizável `<z-date-picker>` em `frontend/src/app/shared/ui/` implementando `ControlValueAccessor`, aceitando/emitindo strings ISO `YYYY-MM-DD` (ou `""`/`null`), exibindo a data formatada em `dd/MM/yyyy` (PT-BR), com popover de calendário mensal posicionado de forma viewport-aware (`fixed z-[70]`), navegação de mês anterior/próximo, atalho `"Hoje"`, botão de limpar (quando opcional) e fechamento por `Escape` ou clique fora.
2. The system SHALL disponibilizar o componente reutilizável `<z-month-picker>` em `frontend/src/app/shared/ui/` implementando `ControlValueAccessor`, aceitando/emitindo strings ISO `YYYY-MM` (ou `""`/`null`), exibindo o mês formatado em PT-BR (ex.: `"Novembro 2026"`), com popover de grade 4x3 de meses (`Jan` a `Dez`) posicionado de forma viewport-aware (`fixed z-[70]`), navegação de ano anterior/próximo, atalho `"Mês atual"` e fechamento por `Escape` ou clique fora.
3. WHEN o usuário abre o modal de Novo Orçamento (`BudgetListPageComponent`) THEN the system SHALL renderizar `<z-month-picker>` no lugar de `<input type="month">`, permitindo selecionar qualquer mês/ano e criar o orçamento normalmente.
4. WHEN o usuário abre o modal de Lançamento (`TransactionFormDrawerComponent`) THEN the system SHALL renderizar `<z-date-picker>` no lugar de `<input type="date">` para o campo `Vencimento (opcional)`, permitindo escolher ou limpar a data sem acionar o seletor nativo do sistema.
5. WHEN o usuário abre o modal de Recorrência (`RecurrencesPageComponent`) THEN the system SHALL renderizar `<z-month-picker>` nos campos `Mês de início` e `Mês de término (inclusivo)` no lugar de `<input type="month">`.
6. The system SHALL conter zero ocorrências de `type="date"` ou `type="month"` em `frontend/src/app/`.

**Independent Test**: Abrir Novo Orçamento, selecionar um mês via `<z-month-picker>`; dentro do orçamento abrir Novo Lançamento, selecionar e limpar um vencimento via `<z-date-picker>`; abrir Recorrências (modo Prazo Definido) e selecionar início e término via `<z-month-picker>`, confirmando ausência de inputs nativos no DOM.

---

### P1: Posicionamento do Botão Voltar na Página de Orçamento ⭐ MVP

**User Story**: Como usuário na página de detalhe de um orçamento mensal, quero que o botão "Voltar" fique ao lado direito do último botão de ação ("Novo Lançamento") para manter o cabeçalho limpo e consistente com a barra de ações.

**Why P1**: Correção direta de layout solicitada pelo usuário na tela mais utilizada do app.

**Acceptance Criteria**:

1. WHEN a página de detalhe do orçamento (`BudgetDetailPageComponent`) é renderizada THEN the system SHALL posicionar `[data-testid="budget-back-btn"]` dentro de `[data-testid="budget-header-actions"]`, imediatamente após `[data-testid="new-transaction-btn"]` (no lado direito), removendo-o de `[data-testid="budget-title-row"]`.
2. WHILE o viewport estiver em largura desktop (`>= 640px`) THEN the system SHALL exibir em `[data-testid="budget-back-btn"]` o ícone `pi-arrow-left` acompanhado do texto `"Voltar"`, com estilo discreto alinhado à altura dos demais botões de ação e navegando para `/budgets`.
3. WHILE o viewport estiver em largura mobile (`< 640px`) THEN the system SHALL exibir `[data-testid="budget-back-btn"]` como botão compacto apenas com ícone `pi-arrow-left` (`aria-label="Voltar para orçamentos"`) à direita de `"Novo"` na mesma linha da barra de ações, sem overflow horizontal nem quebra em duas linhas.

**Independent Test**: Abrir `/budgets/:id` em desktop (`1280x800`) e mobile (`390x844`), verificar geometricamente que `budget-back-btn` está à direita de `new-transaction-btn` na mesma linha e que clicar nele navega para `/budgets`.

---

## Edge Cases

- IF `<z-date-picker>` ou `<z-month-picker>` receber um valor inválido ou vazio via `ngModel` THEN the system SHALL exibir o placeholder sem lançar erro e abrir o calendário no mês/ano atual.
- IF o modal que contém `<z-date-picker>` ou `<z-month-picker>` estiver próximo à borda inferior da viewport (ex.: telas pequenas ou mobile) THEN the system SHALL reposicionar o popover acima do trigger (`placement="top"`) mantendo-o 100% visível dentro da viewport.
- IF o usuário estiver editando um lançamento `INCOME` vinculado a uma categoria `INCOME` inativa THEN the system SHALL manter essa categoria visível na lista do seletor enquanto o tipo permanecer `INCOME`, e removê-la ao trocar o tipo para `EXPENSE`.
- IF a migration `004-seed-reimbursement-category.sql` rodar em um banco onde já exista uma categoria com o mesmo ID ou mesmo par `(LOWER(name), type)` THEN the system SHALL ignorar o insert sem falhar a inicialização do backend.
- WHEN o usuário clicar no botão `Limpar` de `<z-date-picker>` em um lançamento com vencimento preenchido THEN the system SHALL emitir `""` (salvando `dueDate: null` na API) e atualizar o botão para o placeholder.

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| INC-01 | P1: Categorias de Receita Funcionais e Categoria Reembolso / Rateio | Phase 2 (T5, T10) | In Tasks |
| INC-02 | P1: Categorias de Receita Funcionais e Categoria Reembolso / Rateio | Phase 2 (T5) | In Tasks |
| INC-03 | P1: Categorias de Receita Funcionais e Categoria Reembolso / Rateio | Phase 2 (T7, T10) | In Tasks |
| INC-04 | P1: Categorias de Receita Funcionais e Categoria Reembolso / Rateio | Phase 2 (T8) | In Tasks |
| INC-05 | P1: Categorias de Receita Funcionais e Categoria Reembolso / Rateio | Phase 1 (T1, T10) | In Tasks |
| ORIG-01 | P1: Origem / Pagador Contextual em Receitas | Phase 2 (T5, T7, T10) | In Tasks |
| ORIG-02 | P1: Origem / Pagador Contextual em Receitas | Phase 2 (T5, T7) | In Tasks |
| ORIG-03 | P1: Origem / Pagador Contextual em Receitas | Phase 2 (T8, T10) | In Tasks |
| ORIG-04 | P1: Origem / Pagador Contextual em Receitas | Phase 2 (T8) | In Tasks |
| ORIG-05 | P1: Origem / Pagador Contextual em Receitas | Phase 2 (T9, T10) | In Tasks |
| DATE-01 | P1: Componentes Próprios ZardUI de Data e Mês | Phase 1 (T2, T4) | In Tasks |
| DATE-02 | P1: Componentes Próprios ZardUI de Data e Mês | Phase 1 (T3, T4) | In Tasks |
| DATE-03 | P1: Componentes Próprios ZardUI de Data e Mês | Phase 2 (T6, T10) | In Tasks |
| DATE-04 | P1: Componentes Próprios ZardUI de Data e Mês | Phase 2 (T5, T10) | In Tasks |
| DATE-05 | P1: Componentes Próprios ZardUI de Data e Mês | Phase 2 (T7, T10) | In Tasks |
| DATE-06 | P1: Componentes Próprios ZardUI de Data e Mês | Phase 2 (T5, T6, T7, T10) | In Tasks |
| BACK-01 | P1: Posicionamento do Botão Voltar na Página de Orçamento | Phase 2 (T8, T10) | In Tasks |
| BACK-02 | P1: Posicionamento do Botão Voltar na Página de Orçamento | Phase 2 (T8, T10) | In Tasks |
| BACK-03 | P1: Posicionamento do Botão Voltar na Página de Orçamento | Phase 2 (T8, T10) | In Tasks |

**Coverage:** 19 total, 19 mapped to tasks, 0 unmapped ✅

---

## Sources

- Solicitação do usuário em 2026-11-29 e decisões registradas em `.specs/features/09-income-categories-datepickers-ux/context.md`.
- Arquitetura vigente em `.specs/STATE.md` (`AD-003`, `AD-005`, `AD-010`).

---

## Success Criteria

- [ ] Usuário consegue criar uma receita (avulsa ou recorrente) com categoria `Reembolso / Rateio` e `Origem / Pagador = Irmã` e visualizar `De: Irmã` no orçamento.
- [ ] Nenhum input nativo `type="date"` ou `type="month"` resta no frontend; `<z-date-picker>` e `<z-month-picker>` funcionam em desktop e mobile (light e dark mode).
- [ ] Botão `Voltar` da página de orçamento aparece à direita de `Novo Lançamento` em desktop (com texto) e mobile (ícone compacto na mesma linha), com zero erros de console e testes unitários/E2E verdes.
