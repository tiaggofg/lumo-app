# Credit Card Future Bills Context

**Gathered:** 2026-12-01
**Spec:** `.specs/features/11-credit-card-future-bills/spec.md`
**Status:** Ready for spec approval

---

## Feature Boundary

Consolidar parcelas futuras de cartão de crédito retornadas pela Pluggy (`GET /v2/transactions`, `billId == null`, `transactionDate > openDueDate`) em faturas futuras projetadas (`PROJECTED`), exibi-las de forma clara no Open Finance (Drawer do Cartão, resumo nos cards e bloco consolidado multi-cartão) e permitir projetá-las sob demanda como previsões `ESTIMATED` nos orçamentos mensais futuros (`MonthlyBudget`), com atualização automática no sync e promoção contínua para `OPEN` → `CLOSED` sem duplicidade.

---

## Implementation Decisions

### Regra de competência / vencimento das parcelas futuras

- Decisão do usuário: *"Próximo vencimento após a data da parcela (ex.: fatura aberta vence 10/12 -> parcela datada em 31/12 pertence à fatura de 10/01, 31/01 à de 10/02)"*.
- Fórmula determinística: dado o dia de vencimento `D = openDueDate.getDayOfMonth()`, o vencimento de uma parcela futura (`transactionDate > openDueDate`) é a menor data mensal com dia `min(D, lengthOfMonth)` estritamente posterior a `transactionDate` e a `openDueDate`. Essa regra evita colisões em meses curtos como fevereiro (ex.: `D = 28` com parcela `2027-02-28` vai para `2027-03-28`, não colidindo com `2027-01-31` -> `2027-02-28`).

### Onde exibir na interface do Open Finance

- Decisão do usuário: *"Drawer do Cartão (seção/aba Faturas Futuras com breakdown por mês e parcelas) + resumo compacto no card do cartão + bloco consolidado multi-cartão por mês na aba Contas & Cartões"*.
- Sem criar 5ª aba no `/open-finance`; mantém as 4 abas atuais (`Conexões`, `Contas & Cartões`, `Caixa de Entrada`, `Categorias`).

### Fluxo de projeção nos orçamentos futuros (`MonthlyBudget`)

- Decisão do usuário: *"Sob demanda no Drawer (botão 'Projetar no orçamento' por mês e 'Projetar todos'), criando MonthlyBudget futuro se não existir e lançando 1 despesa ESTIMATED com os padrões do cartão (sem passar pela Inbox)"*.
- Faturas futuras (`PROJECTED`) permanecem `NOT_ELIGIBLE` na Inbox para não poluir a Caixa de Entrada com meses distantes.
- Padrões reutilizados de `ImportInboxItemUseCase`: descrição `"Fatura <displayName> (<YYYY-MM>)"`, categoria mapeada de `"05070000"` (ou fallback de categoria de despesa contendo `"cartão"`), beneficiário padrão da conta/conexão, status `ESTIMATED`, `dueDate` igual ao vencimento projetado.

### Comportamento no sync para faturas já projetadas

- Decisão do usuário: *"Auto-atualizar o lançamento ESTIMATED vinculado em cada sync quando entrarem novas parcelas e promover continuamente para fatura OPEN -> CLOSED quando o mês chegar (zero duplicidade, nunca toca PENDING/SETTLED)"*.
- Quando promovida de `PROJECTED` para `OPEN` ou `CLOSED`/`PAID`, se já possuir `linkedTransactionId`, passa para `inboxStatus = IMPORTED` (evitando duplicata na Inbox); se não possuir vínculo, passa a seguir a regra padrão de elegibilidade da conta (`syncToInbox`).

### Agent's Discretion

- Estrutura visual interna do bloco consolidado multi-cartão (tabela/cards + barras proporcionais seguindo o design system ZardUI Royal Indigo & Azul Safira, `AD-009` / `AD-010`) e organização interna da aba/seção "Faturas Futuras" no Drawer do Cartão.
- Detalhes de schema Liquibase (`008-...`) e endpoints REST sob `/api/v1/open-finance/accounts/{accountId}/future-bills/...`.

### Declined / Undiscussed Gray Areas → Assumptions

- Nenhuma área foi recusada pelo usuário. Padrões técnicos e de ciclo de vida (idempotência, tratamento de estornos/créditos futuros, exclusão manual de lançamento vinculado e comportamento quando o banco não retorna parcelas futuras) registrados na tabela `Assumptions & Open Questions` de `spec.md`.

---

## Specific References

- Reutilizar a lógica existente de `SyncBankItemUseCase.java` (`futureCyclePayloads`, `resolveOpenBillTotal`, `syncLinkedBudgetTransactionForBill`) e `ImportInboxItemUseCase.java` (`findOrCreateBudget`, `resolveMappedCategory`).
- Manter 100% compatível com dados reais do Meu Pluggy / Itaú testados na feature `10-pluggy-open-finance`.

---

## Deferred Ideas

- Gráfico de projeção de cartões integrado diretamente ao `/dashboard` principal (pode ser avaliado em feature futura após validar o bloco consolidado em `/open-finance`).
- Projeção de parcelas de compras avulsas cadastradas manualmente fora do Open Finance (fora do escopo; o Lumo já cobre parcelamentos manuais via `RecurringTransaction` modo `INSTALLMENT`, `AD-006`).
