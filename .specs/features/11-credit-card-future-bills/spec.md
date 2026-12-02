# Credit Card Future Bills Specification

**Status**: Draft

## Problem Statement

Durante a sincronização real com o Meu Pluggy (ex.: Itaú), o endpoint `GET /v2/transactions` já retorna parcelas futuras de compras parceladas (`PENDING`, sem `billId`, com `installment_number` e `total_installments`, datadas no fim de cada mês futuro como `2026-12-31`, `2027-01-31`, etc.). Hoje o Lumo persiste essas parcelas em `bank_transactions` com `credit_card_bill_id = NULL` apenas para descontá-las do `account.balance` na fatura aberta atual, mas elas ficam invisíveis na interface e não podem ser projetadas nos orçamentos futuros (`MonthlyBudget`). Esta feature consolida essas parcelas em faturas futuras projetadas (`PROJECTED`), dá visibilidade do comprometimento mensal por cartão e consolidado no Open Finance, e permite projetar previsões `ESTIMATED` nos orçamentos futuros com atualização automática e promoção contínua sem duplicidade.

## Goals

- [ ] Consolidar automaticamente no sync todas as parcelas futuras de cada cartão de crédito em faturas `PROJECTED` por ciclo futuro, vinculando cada parcela à sua fatura futura sem enviá-las à Caixa de Entrada.
- [ ] Exibir o comprometimento futuro de parcelas no card do cartão, em um bloco consolidado multi-cartão na aba `Contas & Cartões` e em uma aba/seção dedicada **Faturas Futuras** no Drawer do Cartão (com listagem de parcelas e busca).
- [ ] Permitir projetar faturas futuras sob demanda (individualmente ou em lote por cartão) como despesas `ESTIMATED` nos respectivos `MonthlyBudget` futuros, criando o orçamento futuro automaticamente quando necessário.
- [ ] Manter as previsões `ESTIMATED` vinculadas sincronizadas automaticamente conforme novas compras parceladas entrarem e promover continuamente `PROJECTED` → `OPEN` → `CLOSED`/`PAID` quando o mês chegar, sem duplicar lançamentos e sem nunca alterar `PENDING` ou `SETTLED`.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
| --- | --- |
| Envio de faturas futuras (`PROJECTED`) para a Caixa de Entrada (Inbox) | Usuário definiu projeção sob demanda no Drawer para não poluir a Inbox com faturas de meses distantes. |
| Diálogo de edição manual por item antes de projetar fatura futura | Usuário escolheu projeção em 1 clique usando os padrões configurados do cartão (categoria/beneficiário padrão), mantendo o fluxo rápido e editável depois no próprio `MonthlyBudget`. |
| Nova 5ª aba dedicada "Projeções" em `/open-finance` | Usuário escolheu integrar o resumo consolidado na aba `Contas & Cartões` e o detalhamento no Drawer do Cartão. |
| Importação item a item das parcelas futuras no `MonthlyBudget` | Mantém o modelo consolidado de 1 lançamento por fatura/cartão no mês de vencimento (`AD-015`). |
| Projeção automática silenciosa no `MonthlyBudget` sem ação do usuário | Projeção inicial no orçamento permanece explícita/opt-in pelo usuário no Drawer; apenas faturas já projetadas são auto-atualizadas no sync. |
| Integração de gráficos de faturas futuras no `/dashboard` principal | Adiado para evolução futura após validação da visão consolidada em `/open-finance`. |
| Novas chamadas externas à Pluggy API | Reutiliza 100% os dados já obtidos em `GET /v2/transactions` durante o sync existente, sem consumo adicional de rate limit. |

---

## Assumptions & Open Questions

Every ambiguity is resolved or recorded here - nothing is left silently unclear.

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Regra de competência/vencimento das parcelas futuras | Menor data mensal com dia de `openDueDate` (clamp ao último dia do mês) estritamente posterior a `transactionDate` e a `openDueDate` (ex.: fatura aberta vence `10/12` → parcela `31/12` entra em `10/01`, `31/01` em `10/02`) | Alinha perfeitamente ao padrão Itaú/Meu Pluggy (datas no fim do mês) e evita colisões em meses curtos como fevereiro quando o dia de vencimento é 28–31 | y |
| Onde exibir projeções futuras na UI | Aba/seção **Faturas Futuras** no Drawer do Cartão + resumo compacto no card do cartão + bloco consolidado multi-cartão por mês na aba `Contas & Cartões` | Dá visão macro multi-cartão sem poluir a navegação principal com uma 5ª aba | y |
| Fluxo de projeção no `MonthlyBudget` | Sob demanda no Drawer (botão "Projetar no orçamento" por mês e "Projetar todos"), criando `MonthlyBudget` futuro se não existir e lançando 1 despesa `ESTIMATED` com padrões do cartão (sem passar pela Inbox) | Mantém a Inbox focada no presente/passado recente e agiliza o planejamento futuro | y |
| Sincronização de previsões já projetadas e promoção de ciclo | Auto-atualizar lançamento `ESTIMATED` vinculado a cada sync quando entrarem novas parcelas e promover `PROJECTED` → `OPEN` → `CLOSED`/`PAID` preservando o mesmo `linkedTransactionId` (nunca altera `PENDING` ou `SETTLED`) | Elimina duplicidade de faturas quando o mês vira e mantém a previsão fiel ao cartão | y |
| Créditos e estornos futuros em um ciclo `PROJECTED` | `totalAmount` da fatura futura é a soma líquida (`DEBIT` menos `CREDIT`) limitada a `>= 0.00`; faturas futuras com `totalAmount == 0.00` não são exibidas como comprometimento ativo nem podem ser projetadas | Coerente com `resolveOpenBillTotal` e com a invariante `Money.positive` de `Transaction` | y |
| Parcelas futuras que deixam de existir ou ficam zeradas em sync posterior | Se a fatura `PROJECTED` não tiver `linkedTransactionId`, é removida do espelho; se já tiver `linkedTransactionId`, é atualizada para `0.00` preservando a `Transaction` do usuário intacta | Evita faturas fantasmas sem causar perda silenciosa de dados já lançados no orçamento | y |
| Exclusão manual da `Transaction` projetada no `MonthlyBudget` | `OpenFinanceUnlinkPort.unlinkTransaction` limpa `linkedTransactionId` e mantém a fatura `PROJECTED` com `inboxStatus = NOT_ELIGIBLE` | Permite projetar novamente sob demanda no Drawer sem jogar a fatura futura para a Inbox | y |
| Comportamento quando banco/conector não retorna parcelas futuras | Nenhuma fatura `PROJECTED` é criada; Drawer exibe estado vazio claro e bloco consolidado não mostra meses vazios | Nem todas as instituições Open Finance enviam parcelas futuras antecipadamente | y |
| Proteção de acesso e limites | Todos os novos endpoints ficam sob `/api/v1/open-finance/**` protegidos por `AuthRequestFilter` (`401` RFC 9457); zero chamadas adicionais à Pluggy API | Reutiliza a autenticação de sessão existente (`AD-011`) sem impacto no rate limit da Pluggy | y |
| Dimensões implícitas cobertas (escopo Large) | Todas as 9 dimensões (validação/limites, falha parcial/transacionalidade, idempotência/dedup, auth/rate limit, concorrência/ordenação, ciclo de vida, observabilidade, falha externa/ausência de parcelas, integridade de estados) cobertas nos critérios abaixo | Nenhuma dimensão implícita aplicável ficou descoberta | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync ⭐ MVP

**User Story**: Como usuário do Lumo, quero que o sync do Open Finance agrupe automaticamente as parcelas futuras do meu cartão de crédito em faturas futuras projetadas (`PROJECTED`) por mês de vencimento e as promova continuamente quando o mês chegar, para acompanhar compromissos futuros sem duplicar faturas nem poluir a Caixa de Entrada.

**Why P1**: É a base de domínio e sincronização que transforma as `bank_transactions` futuras já sincronizadas em faturas futuras consultáveis, atualizáveis e promovíveis sem duplicidade.

**Acceptance Criteria**:

1. `FB-01`: WHEN `SyncBankItemUseCase` sincronizar uma conta `CREDIT_CARD` que contenha transações sem `billId` com `transactionDate` posterior a `openDueDate` THEN the system SHALL agrupar essas transações por data de vencimento futura e criar ou atualizar uma `CreditCardBill` com `status = PROJECTED`, `externalBillId = PROJECTED:<dueDate>` e `inboxStatus = NOT_ELIGIBLE`, vinculando cada transação futura ao respectivo `credit_card_bill_id`.
2. `FB-02`: The system SHALL calcular a data de vencimento (`dueDate`) de cada parcela futura como a menor data mensal cujo dia é `min(openDueDate.dayOfMonth, lengthOfMonth)` e que seja estritamente posterior a `transactionDate` e estritamente posterior a `openDueDate`.
3. `FB-03`: The system SHALL calcular o `totalAmount` de cada fatura `PROJECTED` como a soma dos valores de transações `DEBIT` menos `CREDIT` vinculadas àquele ciclo futuro (limitado a `>= 0.00`), mantendo o desconto das parcelas futuras em `resolveOpenBillTotal` para o cálculo exato da fatura `OPEN` atual.
4. `FB-04`: WHILE uma `CreditCardBill` estiver com `status = PROJECTED` the system SHALL mantê-la com `inboxStatus = NOT_ELIGIBLE`, excluí-la das consultas de `GET /api/v1/open-finance/inbox` e não contabilizá-la em `pendingInboxCount`, independentemente de `account.syncToInbox`.
5. `FB-05`: WHEN uma nova sincronização ocorrer para o mesmo cartão THEN the system SHALL atualizar de forma idempotente as faturas `PROJECTED` existentes (recalculando `totalAmount` e reatribuindo parcelas) e remover faturas `PROJECTED` sem `linkedTransactionId` que ficaram sem parcelas ou com `totalAmount = 0.00` (mantendo em `0.00` sem excluir a `Transaction` do orçamento quando houver `linkedTransactionId`).
6. `FB-06`: WHEN o ciclo de uma fatura `PROJECTED` alcançar a fatura `OPEN` atual (vencimento dentro de `±5` dias de `openDueDate`) ou receber uma fatura real `CLOSED`/`PAID` da Pluggy (vencimento dentro de `±5` dias de `remoteBill.dueDate`) THEN the system SHALL promover o registro `PROJECTED` no lugar atualizando `externalBillId`, `status`, `dueDate`, `closeDate` e `totalAmount`, preservando `linkedTransactionId` e definindo `inboxStatus = IMPORTED` se já estiver vinculada ou recalculando `PENDING_REVIEW`/`NOT_ELIGIBLE` conforme `syncToInbox` caso não esteja vinculada.
7. `FB-07`: WHILE uma fatura `PROJECTED` (ou promovida para `OPEN`/`CLOSED`/`PAID`) possuir `linkedTransactionId` apontando para uma `Transaction` com `status = ESTIMATED` e `totalAmount > 0` WHEN um novo sync atualizar o valor ou status da fatura THEN the system SHALL atualizar automaticamente o valor e o `dueDate` da `Transaction` vinculada (promovendo `ESTIMATED` para `PENDING` ao fechar a fatura), e NEVER alterar transações já em `PENDING` ou `SETTLED`.

**Independent Test**: Executar `SyncBankItemUseCase` com transações futuras simuladas do Itaú (`2026-12-31`, `2027-01-31`, `2027-02-28`) para um cartão com `openDueDate = 2026-12-10`, verificar a criação das faturas `PROJECTED` em `2027-01-10`, `2027-02-10` e `2027-03-10` ausentes da Inbox, re-sincronizar com uma nova compra parcelada verificando atualização automática da `Transaction` `ESTIMATED` vinculada, e avançar o relógio/fatura verificando promoção `PROJECTED -> OPEN -> CLOSED` sem duplicação.

---

### P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance ⭐ MVP

**User Story**: Como usuário do Lumo, quero visualizar quanto já está comprometido em parcelas futuras por mês — tanto consolidado para todos os meus cartões quanto detalhado compra a compra no drawer de cada cartão — para planejar meu orçamento dos próximos meses com clareza.

**Why P1**: Sem visualização clara do comprometimento mensal consolidado e das parcelas que compõem cada fatura futura, o usuário não consegue entender nem validar seus gastos futuros antes de projetá-los.

**Acceptance Criteria**:

1. `FB-08`: WHEN `GET /api/v1/open-finance/overview` for consultado THEN the system SHALL retornar em cada item de `creditCards` os campos `futureInstallmentsTotal` e `futureMonthsCount` (considerando apenas faturas `PROJECTED` com `totalAmount > 0`) e retornar na raiz `futureBillProjections` agrupando todas as faturas `PROJECTED` ativas (`totalAmount > 0`) por mês de competência (`YYYY-MM`) em ordem cronológica crescente, com total consolidado mensal, quantidade de parcelas e detalhamento por cartão (`bankAccountId`, `cardDisplayName`, `institutionName`, `billId`, `dueDate`, `amount`, `installmentsCount`, `linkedBudgetId`, `linkedCompetenceMonth`).
2. `FB-09`: WHEN `GET /api/v1/open-finance/accounts/{accountId}/credit-card` for consultado THEN the system SHALL retornar `bills` (faturas `OPEN`, `CLOSED` e `PAID` mantendo a ordenação atual), `futureBills` (faturas `PROJECTED` com `totalAmount > 0` ordenadas por `dueDate` crescente), `futureInstallmentsTotal`, e permitir selecionar qualquer fatura (inclusive `PROJECTED`) via `billId` com filtro textual `search` sobre suas compras e cálculo de `filteredPurchasesTotal` (somando `DEBIT` e subtraindo `CREDIT`).
3. `FB-10`: WHERE um cartão possuir `futureMonthsCount > 0` na aba `Contas & Cartões` THEN the system SHALL exibir no card desse cartão um resumo compacto com o valor total comprometido em parcelas futuras e a quantidade de meses futuros.
4. `FB-11`: WHERE ao menos um cartão possuir faturas futuras projetadas na aba `Contas & Cartões` THEN the system SHALL exibir um bloco consolidado **"Projeção de Faturas Futuras"** listando o total comprometido por mês futuro (`YYYY-MM`) em ordem cronológica crescente, o detalhamento por cartão em cada mês e o total geral comprometido, permitindo clicar em um cartão/mês para abrir o Drawer do Cartão diretamente naquele mês futuro.
5. `FB-12`: WHEN o usuário abrir o Drawer de um cartão (`Ver faturas`) THEN the system SHALL exibir alternância entre as visões **"Faturas"** (atual/histórico) e **"Faturas Futuras"** (com contador de meses futuros), e na visão **"Faturas Futuras"** listar os meses futuros em ordem cronológica crescente com valor comprometido, data de vencimento, status de projeção no orçamento e detalhamento das parcelas do mês selecionado (data, descrição, badge `n/total`, categoria e valor) com campo de busca funcional e total filtrado.
6. `FB-13`: WHILE o cartão não possuir faturas futuras (`futureBills` vazio) na visão **"Faturas Futuras"** do Drawer THEN the system SHALL exibir o estado vazio `"Nenhuma parcela futura identificada para este cartão."`, e em todas as telas manter layout responsivo sem overflow horizontal em `390px` (mobile) e `1280px+` (desktop), além de estados de carregamento e erro com ação `"Tentar novamente"`.
7. `FB-14`: WHILE uma fatura futura possuir `linkedBudgetId` preenchido THEN the system SHALL exibir no Drawer o badge de vínculo e o link `"Ver no orçamento <YYYY-MM>"` que fecha o Drawer e navega para `/budgets/<linkedBudgetId>`.

**Independent Test**: Abrir `/open-finance` na aba `Contas & Cartões` com cartões contendo parcelas futuras, conferir o resumo no card do cartão e o bloco consolidado multi-cartão, clicar em um mês/cartão e verificar no Drawer a aba **Faturas Futuras**, troca de meses, busca de parcelas e visualização em mobile (`390px`) e desktop (`1280px`).

---

### P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` ⭐ MVP

**User Story**: Como usuário do Lumo, quero projetar uma fatura futura específica ou todas as faturas futuras de um cartão diretamente nos orçamentos mensais correspondentes como despesas `ESTIMATED` em 1 clique, para que meus orçamentos futuros já reflitam os parcelamentos comprometidos.

**Why P1**: Fecha o ciclo completo entre o espelho Open Finance e o planejamento financeiro do Lumo (`MonthlyBudget`), garantindo que o usuário decida quais cartões/meses entram no orçamento e possa remover/reprojetar livremente.

**Acceptance Criteria**:

1. `FB-15`: WHEN `POST /api/v1/open-finance/accounts/{accountId}/future-bills/{billId}/project` for chamado para uma fatura `PROJECTED` com `totalAmount > 0` e `linkedTransactionId == null` THEN the system SHALL localizar ou criar o `MonthlyBudget` do mês de vencimento (`YYYY-MM` de `bill.dueDate`, materializando recorrências via `CreateMonthlyBudgetUseCase` quando criado), criar 1 `Transaction` de tipo `EXPENSE` com `status = ESTIMATED`, `description = "Fatura <displayName> (<YYYY-MM>)"` (truncada a 140 caracteres), `amount = bill.totalAmount`, `dueDate = bill.dueDate`, categoria mapeada de `"05070000"` (ou fallback de categoria ativa de despesa contendo `"cartão"`), e beneficiário padrão do cartão (ou da conexão Pluggy), vincular `bill.linkedTransactionId = transaction.id` mantendo `bill.inboxStatus = NOT_ELIGIBLE`, e retornar HTTP `201` com `billId`, `transactionId`, `monthlyBudgetId`, `competenceMonth`, `amount` e `budgetCreated`.
2. `FB-16`: WHEN `POST /api/v1/open-finance/accounts/{accountId}/future-bills/project-all` for chamado para um cartão THEN the system SHALL projetar de forma atômica (única transação) todas as faturas `PROJECTED` desse cartão com `totalAmount > 0` e `linkedTransactionId == null` em ordem cronológica crescente, ignorando as já projetadas, e retornar HTTP `200` com `projectedCount`, `skippedCount`, `budgetsCreatedCount` e a lista `projectedItems`.
3. `FB-17`: IF uma requisição aos endpoints de projeção não estiver autenticada THEN the system SHALL retornar HTTP `401` RFC 9457; IF `accountId` ou `billId` não existir ou `billId` não pertencer a `accountId` THEN the system SHALL retornar HTTP `404` RFC 9457; IF a conta não for `CREDIT_CARD`, a fatura não tiver `status = PROJECTED` ou `totalAmount <= 0` THEN the system SHALL retornar HTTP `422` RFC 9457; IF `POST .../future-bills/{billId}/project` for chamado para uma fatura já vinculada (`linkedTransactionId != null`) THEN the system SHALL retornar HTTP `409` RFC 9457.
4. `FB-18`: WHEN o usuário excluir manualmente uma `Transaction` no `MonthlyBudget` que estava vinculada a uma fatura `PROJECTED` THEN the system SHALL limpar `linkedTransactionId` na fatura `PROJECTED` mantendo `inboxStatus = NOT_ELIGIBLE`, sem inseri-la na Inbox e permitindo projetá-la novamente no Drawer.
5. `FB-19`: WHEN o usuário clicar em `"Projetar no orçamento"` em um mês futuro não vinculado no Drawer THEN the system SHALL chamar o endpoint de projeção individual com estado de carregamento no botão, exibir toast de confirmação indicando o mês projetado (e se o orçamento futuro foi criado) e atualizar o Drawer e o overview exibindo o link `"Ver no orçamento <YYYY-MM>"`.
6. `FB-20`: WHERE existirem 1 ou mais faturas futuras não projetadas no Drawer THEN the system SHALL exibir o botão `"Projetar todos"`, e WHEN o usuário clicar nele THEN the system SHALL chamar `project-all` com estado de carregamento, exibir toast com a quantidade de faturas projetadas e orçamentos criados e atualizar o Drawer e o overview com os links para todos os orçamentos projetados.

**Independent Test**: No Drawer do cartão na aba **Faturas Futuras**, clicar em `"Projetar no orçamento"` em um mês cujo `MonthlyBudget` ainda não existe, verificar criação do orçamento + lançamento `ESTIMATED` + link funcional; clicar em `"Projetar todos"` para projetar os meses restantes sem duplicar o primeiro; excluir o lançamento no orçamento e confirmar que a fatura futura volta a exibir `"Projetar no orçamento"` sem aparecer na Inbox.

---

## Edge Cases

- IF a data de vencimento do cartão for dia 29, 30 ou 31 e o mês futuro tiver menos dias (ex.: fevereiro com 28 dias) THEN the system SHALL aplicar clamp para o último dia válido daquele mês (`2027-02-28`) e manter a condição estritamente posterior a `transactionDate` (ex.: `2027-02-28` com dia de vencimento 28 pertence à fatura de `2027-03-28`, evitando colisão com `2027-01-31` -> `2027-02-28`).
- IF `account.balanceDueDate` estiver nulo na resposta da Pluggy THEN the system SHALL usar o dia de `openDueDate` resolvido por `resolveOpenBillDueDate` (dia 10 do mês seguinte) de forma consistente para todas as faturas futuras.
- IF uma compra futura for estornada ou cancelada no cartão, fazendo com que a soma líquida (`DEBIT - CREDIT`) de um mês futuro fique `<= 0.00` THEN the system SHALL gravar `totalAmount = 0.00` (removendo a fatura `PROJECTED` se não vinculada), ocultar esse mês das listas de faturas futuras ativas e rejeitar qualquer tentativa de projeção com HTTP `422`.
- IF o usuário alterar manualmente no `MonthlyBudget` o status de uma fatura projetada de `ESTIMATED` para `PENDING` ou `SETTLED` THEN the system SHALL preservar integralmente valor, data e status em todos os syncs subsequentes e na promoção `PROJECTED -> OPEN -> CLOSED`.
- IF o usuário clicar em `"Projetar todos"` quando todas as faturas futuras do cartão já estiverem projetadas THEN the system SHALL retornar HTTP `200` com `projectedCount = 0` e `skippedCount = N` sem criar lançamentos duplicados (e o botão `"Projetar todos"` fica oculto na UI quando não há pendentes).
- IF uma fatura `PROJECTED` tiver vencimento no mesmo mês de uma fatura `CLOSED`/`PAID` que já chegou da Pluggy (ex.: usuário ficou 2 meses sem sincronizar) THEN the system SHALL promover diretamente a fatura `PROJECTED` para `CLOSED`/`PAID` (correspondência `±5` dias no `dueDate`) preservando `linkedTransactionId`, evitando criar fatura duplicada para o mesmo mês.
- IF duas requisições simultâneas tentarem sincronizar o mesmo item bancário THEN the system SHALL manter o guard de concorrência existente (`inFlightItems`, HTTP `409`) garantindo ausência de faturas `PROJECTED` duplicadas para o mesmo `(bank_account_id, external_bill_id)`.

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| FB-01 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-02 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-03 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-04 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-05 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-06 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-07 | P1: Consolidação, Atualização e Promoção de Faturas Futuras no Sync | Specify | Pending |
| FB-08 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-09 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-10 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-11 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-12 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-13 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-14 | P1: Visualização de Faturas Futuras no Drawer do Cartão e Visão Consolidada no Open Finance | Specify | Pending |
| FB-15 | P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` | Specify | Pending |
| FB-16 | P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` | Specify | Pending |
| FB-17 | P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` | Specify | Pending |
| FB-18 | P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` | Specify | Pending |
| FB-19 | P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` | Specify | Pending |
| FB-20 | P1: Projeção Sob Demanda de Faturas Futuras no `MonthlyBudget` | Specify | Pending |

**Coverage:** 20 total, 0 mapped to tasks, 20 unmapped (aguardando aprovação da spec para Design e Tasks)

---

## Sources

- `.specs/features/11-credit-card-future-bills/context.md` - decisões de produto confirmadas pelo usuário (mapeamento de vencimento, superfícies de UI, projeção sob demanda e auto-atualização/promoção no sync).
- `.specs/STATE.md` - decisões arquiteturais ativas (`AD-003`, `AD-004`, `AD-005`, `AD-006`, `AD-010`, `AD-011`, `AD-015`).
- `backend/src/main/java/io/github/tiaggofg/lumo/application/openfinance/SyncBankItemUseCase.java` - separação existente entre `currentCyclePayloads` e `futureCyclePayloads` e atualização de transações `ESTIMATED` vinculadas.

---

## Success Criteria

- [ ] Após sincronizar um cartão com parcelas futuras do Meu Pluggy, todos os meses futuros aparecem corretamente agrupados no card, no bloco consolidado multi-cartão e no Drawer do Cartão com soma exata e zero itens extras na Inbox.
- [ ] O usuário consegue projetar um mês futuro ou todos os meses futuros em 1 clique no Drawer, com criação automática de `MonthlyBudget` futuros quando ausentes e atualização automática do lançamento `ESTIMATED` em syncs subsequentes.
- [ ] Ao virar o ciclo de faturamento (`PROJECTED` → `OPEN` → `CLOSED`), o lançamento projetado é preservado sem duplicação na Inbox nem no orçamento, e lançamentos `PENDING`/`SETTLED` nunca são alterados pelo sync.
- [ ] 100% dos critérios (`FB-01`..`FB-20`) cobertos por testes automatizados (unitários backend/frontend, integração Testcontainers e E2E Playwright desktop + mobile) e aprovados no SonarQube Quality Gate.
