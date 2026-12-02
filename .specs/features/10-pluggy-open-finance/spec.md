# Pluggy Open Finance Integration Specification

**Status**: Approved
**Approved**: 2026-12-01 - user: "sim, eu aprovo"

## Problem Statement

Manter o orçamento mensal do Lumo exige lançar manualmente despesas, receitas e valores de faturas consultando diversos aplicativos bancários. A alternativa anterior de importar arquivos PDF, CSV ou OFX de extratos e faturas é frágil por variar entre bancos e carecer de identificadores estáveis. Integrar o Lumo diretamente à Pluggy API (compatível com o fluxo gratuito pessoal do **Meu Pluggy**, `meu.pluggy.ai`) traz contas, saldos, faturas e extratos padronizados via Open Finance Brasil em tempo real e sob demanda, sem duplicar lançamentos planejados no orçamento.

## Goals

- [ ] Permitir conectar 1 ou mais contas `meu.pluggy.ai` / aplicações Pluggy pela interface do Lumo (via cadastro manual de `itemId` ou **Pluggy Connect Widget** `pluggy-connect-sdk`) com credenciais criptografadas em repouso.
- [ ] Sincronizar contas correntes/poupança, cartões de crédito, faturas e transações bancárias via `https://api.pluggy.ai` (usando `GET /v2/transactions` com cursor `after` e Webhooks assinados `X-Pluggy-Signature`) sem duplicação.
- [ ] Disponibilizar visão consolidada de contas, saldos, limites e detalhamento completo de compras por fatura de cartão de crédito.
- [ ] Fornecer uma **Caixa de Entrada (Inbox)** para revisar, importar como novo lançamento, conciliar com lançamentos/recorrências existentes ou ignorar movimentações bancárias e faturas consolidadas no `MonthlyBudget`.
- [ ] Sugerir automaticamente `Beneficiary` (por conta/cartão) e `Category` (via mapeamento configurável Categoria Pluggy → Categoria Lumo) editáveis antes da confirmação na Inbox.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
| --- | --- |
| Upload e parsing de arquivos PDF, CSV ou OFX de extratos e faturas | Pivô estratégico decidido pelo usuário em favor da integração direta via Open Finance (Meu Pluggy). |
| Sincronização de Investimentos (`/investments`) e Empréstimos (`/loans`) | Fora do escopo do MVP; foco exclusivo em contas bancárias (`BANK`) e cartões de crédito (`CREDIT_CARD`). |
| Iniciação de Pagamentos Pix (ITP) | Lumo atua apenas como consumidor read-only de dados bancários via Open Finance. |
| Importação automática direta no `MonthlyBudget` sem revisão na Inbox | Usuário definiu revisão explícita na Inbox para impedir duplicação com `RecurringTransaction` e dupla contagem. |
| Importação item a item de compras de cartão de crédito no `MonthlyBudget` | Usuário definiu modelo de fatura consolidada (1 lançamento por fatura no mês de vencimento), mantendo compras detalhadas na tela do cartão. |
| Job agendado (cron) de sincronização em background no backend | Usuário escolheu sincronização manual sob demanda + Webhooks em tempo real no MVP. |
| Categorização customizada por LLM/ML ou regras automáticas de auto-aprovação | Complexidade desnecessária no MVP; atendido por mapeamento determinístico Categoria Pluggy → Categoria Lumo. |
| Isolamento multi-tenant por `Household` | Mantém workspace único compartilhado conforme `AD-011`. |

---

## Assumptions & Open Questions

Every ambiguity is resolved or recorded here - nothing is left silently unclear.

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Fluxo de entrada das movimentações no orçamento mensal | Caixa de Entrada (Inbox) com ações de importar, conciliar ou ignorar (individual e em lote) | Evita duplicar `RecurringTransaction` e transferências internas no `MonthlyBudget` | y |
| Tratamento de Cartão de Crédito no orçamento | Fatura consolidada como 1 lançamento no mês de vencimento (`dueDate`); compras detalhadas apenas na tela do cartão | Alinha o orçamento mensal ao fluxo de caixa real e evita dupla contagem | y |
| Fatura aberta vs. fechada na Inbox | Ambas disponíveis: fatura aberta entra como `ESTIMATED` atualizável até fechar; fechada como `PENDING`/`SETTLED` | Permite acompanhar a projeção da fatura no mês corrente sem sobrescrever histórico pago | y |
| Credenciais e conexão com Meu Pluggy | 1 ou mais credenciais Pluggy na UI (criptografadas no banco) + `itemId` manual + Widget `pluggy-connect-sdk` | Suporta mais de uma conta `meu.pluggy.ai` na família (5 bancos/conta) e facilita reautenticação | y |
| Escopo bancário e estratégia de sincronização | Contas correntes/poupança + cartões/faturas com sync manual + Webhooks Pluggy no MVP | Entrega atualização em tempo real no auto-sync diário da Pluggy com fallback manual imediato | y |
| Sugestão de Beneficiário e Categoria na Inbox | Beneficiário padrão configurável por conta/cartão + mapeamento configurável Categoria Pluggy → Categoria Lumo | Reduz esforço manual preservando controle total antes de gravar no orçamento | y |
| Janela histórica inicial na primeira sincronização de um item | Últimos 90 dias (`dateFrom = hoje - 90 dias`) na primeira sincronização, e a partir da última sincronização com margem de segurança de 7 dias nas sincronizações seguintes | Evita puxar anos de extrato antigo na VPS de 1 GB RAM (`AD-013`) e captura alterações tardias de transações `PENDING` para `POSTED` | y |
| Chave mestra de criptografia dos segredos Pluggy | Variável de ambiente `LUMO_OPEN_FINANCE_ENCRYPTION_KEY` (mínimo 32 bytes; valor determinístico em `%dev`/`%test`; em `%prod`, se ausente/curta, o restante do Lumo inicia normalmente e operações Open Finance que exigem criptografia retornam `503 Service Unavailable` RFC 9457) | Protege `clientSecret` e `webhookSecret` em repouso com `AES-256-GCM` sem derrubar orçamentos/login caso o deploy ocorra antes de adicionar a variável no Portainer | y |
| Cooldown de disparo remoto (`PATCH /items/{id}`) | Mínimo de 5 minutos entre disparos remotos do mesmo item; dentro da janela, a sincronização manual apenas reconsulta os dados atuais na Pluggy (`GET`) sem chamar `PATCH /items/{id}` | Respeita o rate limit da Pluggy (20 req/min por IP e restrição horária por item em apps novos) evitando `429` | y |
| Transações com valor `0.00` ou faturas com total `<= 0.00` | Exibidas no espelho bancário/tela do cartão, porém não elegíveis para importação na Inbox | `Transaction` no domínio exige estritamente `amount > 0` (`Transaction.validateAmount`) | y |
| Exclusão de conexão ou item Pluggy após importações | Remove o espelho Open Finance (`bank_items`, `bank_accounts`, `bank_transactions`, `credit_card_bills`) preservando integralmente todas as `Transaction` já criadas ou conciliadas no `MonthlyBudget` | Garante integridade histórica do orçamento mesmo se o usuário desconectar um banco | y |
| Larguras de viewport da interface Open Finance | Mobile `390px` (layout em cards empilhados sem overflow horizontal) e Desktop `1280px+` (tabelas e painéis fluidos) | Alinhado ao padrão responsivo estabelecido em `08-mobile-ui-ux-polish` e `AD-009` | y |
| Dimensões implícitas cobertas (escopo Complex) | Todas as 9 dimensões (validação/limites, falha parcial, idempotência/dedup, auth/rate limit, concorrência/ordenação, ciclo de vida, observabilidade, falha de dependência externa, integridade de estados) mapeadas diretamente nos critérios de aceite abaixo | Nenhuma dimensão implícita aplicável ficou sem cobertura; nenhuma marcada como N/A | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Credenciais Pluggy e Conexão de Itens (`MeuPluggy` manual + Widget) ⭐ MVP

**User Story**: Como usuário do Lumo, quero cadastrar uma ou mais aplicações Pluggy (`clientId`, `clientSecret`, `webhookSecret`) e vincular meus bancos do Meu Pluggy manualmente por `itemId` ou pelo Widget Pluggy Connect, para conectar as contas bancárias da minha família de forma segura.

**Why P1**: Sem credenciais cadastradas e itens bancários vinculados não é possível autenticar na Pluggy nem sincronizar qualquer conta ou fatura.

**Acceptance Criteria**:

1. WHEN um usuário autenticado acessa `Open Finance` → aba `Conexões` e submete uma nova credencial Pluggy com `label` (1 a 80 caracteres), `clientId` (UUID válido), `clientSecret` (não vazio), `webhookSecret` (opcional) e `defaultBeneficiaryId` (opcional) THEN the system SHALL validar as credenciais chamando `POST https://api.pluggy.ai/auth`, criptografar `clientSecret` e `webhookSecret` em repouso com `AES-256-GCM` e retornar `201 Created` contendo `clientId`, `hasClientSecret: true` e `hasWebhookSecret` booleano, sem nunca expor `clientSecret` ou `webhookSecret` na resposta.
2. IF `POST https://api.pluggy.ai/auth` retornar `401 Unauthorized` ou `403 Forbidden` ao cadastrar ou atualizar uma credencial Pluggy THEN the system SHALL rejeitar a operação com `422 Unprocessable Entity` em formato RFC 9457 (`application/problem+json`) sem persistir credenciais inválidas.
3. WHEN um usuário edita uma credencial Pluggy existente deixando `clientSecret` ou `webhookSecret` em branco THEN the system SHALL preservar os segredos criptografados já armazenados e atualizar apenas os campos enviados.
4. WHEN um usuário visualiza uma credencial cadastrada na aba `Conexões` THEN the system SHALL exibir o status da conexão, a URL pronta do Webhook (`POST /api/v1/open-finance/webhooks/pluggy/{connectionId}`) com botão `Copiar URL`, indicação se o segredo de Webhook está configurado e a lista de itens bancários (`itemId`) vinculados.
5. WHEN um usuário clica em `Vincular Item por ID` informando um `itemId` (UUID válido) para uma credencial Pluggy THEN the system SHALL consultar `GET https://api.pluggy.ai/items/{itemId}` na Pluggy, persistir o item vinculado com nome do conector e status de execução (`executionStatus`) de forma idempotente (`409 Conflict` se o `itemId` já estiver vinculado à mesma conexão) e disparar a sincronização inicial de contas, faturas e transações.
6. WHEN um usuário clica em `Conectar via Pluggy Connect` em uma credencial Pluggy THEN the system SHALL solicitar ao backend um `connectToken` temporário (`POST https://api.pluggy.ai/connect_token`), abrir o modal do `pluggy-connect-sdk` no frontend e, ao receber o evento `onSuccess` com o `item.id`, registrar automaticamente o item no backend e iniciar a sincronização inicial.
7. WHEN um item bancário está em estado `LOGIN_ERROR`, `OUTDATED` ou `WAITING_USER_INPUT` e o usuário clica em `Reautenticar` THEN the system SHALL solicitar um `connectToken` vinculado ao `itemId` existente, abrir o `pluggy-connect-sdk` no modo `updateItem` e atualizar o status do item no Lumo ao concluir com sucesso.
8. WHEN um usuário clica em `Remover` em um item bancário ou em uma credencial Pluggy THEN the system SHALL exigir confirmação em `<z-confirm-dialog>` informando que os lançamentos já importados ou conciliados no orçamento serão mantidos, e após confirmação remover os registros Open Finance mantendo todas as `Transaction` do `MonthlyBudget` intactas.
9. The system SHALL exigir autenticação válida (`lumo_access`) em todos os endpoints de gerenciamento `/api/v1/open-finance/**` (exceto o endpoint de recebimento de Webhook), retornando `401 Unauthorized` em `application/problem+json` para requisições não autenticadas.

**Independent Test**: Cadastrar uma credencial Pluggy (com cliente HTTP simulado em teste ou credencial sandbox), vincular um item via `itemId` e via `connect-token`, verificar no banco que `clientSecret` não está em texto claro e confirmar que a API nunca retorna o segredo.

---

### P1: Sincronização de Contas, Transações (`/v2/transactions`), Faturas (`/bills`) e Webhooks ⭐ MVP

**User Story**: Como usuário do Lumo, quero sincronizar contas correntes/poupança, cartões de crédito, faturas e transações tanto manualmente quanto automaticamente via Webhooks da Pluggy, para manter o Lumo sempre atualizado sem duplicar registros.

**Why P1**: O motor de sincronização confiável e idempotente (com Webhooks em tempo real e sync manual) é o núcleo da integração Open Finance.

**Acceptance Criteria**:

1. WHEN uma sincronização de um item Pluggy é executada THEN the system SHALL obter ou reutilizar uma `apiKey` válida em memória (renovando preventivamente antes do TTL de 2 horas ou em caso de `401`), buscar as contas via `GET /accounts?itemId={itemId}` e persistir contas do tipo `BANK` (`CHECKING_ACCOUNT`, `SAVINGS_ACCOUNT`) e `CREDIT` (`CREDIT_CARD`) com saldo, moeda, nome, últimos dígitos e metadados de cartão (`creditLimit`, `availableCreditLimit`, `balanceCloseDate`, `balanceDueDate`).
2. WHEN o sistema sincroniza transações de uma conta bancária (`BANK`) THEN the system SHALL consultar exclusivamente `GET /v2/transactions` com `accountId`, `dateFrom` (`hoje - 90 dias` na primeira sincronização ou `lastSyncedAt - 7 dias` nas subsequentes) e paginação por cursor `after` até `next` ser nulo, normalizando cada valor para positivo (`|amount|`) com tipo `EXPENSE` (`DEBIT`) ou `INCOME` (`CREDIT`).
3. WHEN o sistema sincroniza uma conta de cartão de crédito (`CREDIT_CARD`) THEN the system SHALL consultar `GET /bills?accountId={accountId}` para persistir faturas fechadas/pagas, consultar `GET /bills/{billId}/transactions` para vincular compras às faturas fechadas e consultar `GET /v2/transactions?accountId={accountId}` para capturar compras da fatura aberta (`OPEN` / `billId == null`), consolidando a fatura aberta atual a partir de `balanceCloseDate`, `balanceDueDate` e saldo/compras em aberto.
4. The system SHALL garantir deduplicação idempotente por `(bank_account_id, external_transaction_id)` para transações bancárias e por `(bank_account_id, external_bill_id)` para faturas, atualizando em lugar (`upsert`) campos mutáveis como `status` (`PENDING` → `POSTED`), `amount`, `category` e `billId` sem criar duplicatas nem regredir itens já resolvidos na Inbox.
5. WHEN o usuário aciona `Sincronizar agora` em um item bancário THEN the system SHALL disparar `PATCH /items/{itemId}` apenas se o item não tiver sido disparado nos últimos 5 minutos (caso contrário executa leitura imediata via `GET`), retornando um resumo da sincronização (`accountsSynced`, `transactionsAdded`, `transactionsUpdated`, `billsSynced`, `syncedAt`).
6. WHILE uma sincronização para o mesmo `itemId` estiver em andamento THEN the system SHALL serializar ou rejeitar novas requisições concorrentes para esse item com `409 Conflict` (no endpoint manual) ou coalescer o processamento assíncrono (em webhooks), impedindo escrita concorrente duplicada.
7. WHEN a Pluggy envia `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` com header `X-Pluggy-Signature` (`t=<unix>,v1=<hex>`) THEN the system SHALL validar a assinatura `HMAC-SHA256` sobre `<t>.<raw body>` em comparação tempo-constante usando o `webhookSecret` descriptografado da conexão e rejeitar timestamps com desvio superior a 5 minutos (`300 segundos`).
8. IF `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` for chamado sem `webhookSecret` configurado na conexão, com assinatura ausente/inválida ou com timestamp expirado THEN the system SHALL responder `401 Unauthorized` em `application/problem+json` e registrar log estruturado sem processar o payload.
9. WHEN um webhook válido é recebido para eventos `item/created`, `item/updated`, `transactions/created`, `transactions/updated` ou `transactions/deleted` THEN the system SHALL registrar deduplicação por `eventId` quando presente, disparar a sincronização do `itemId` afetado (ou marcar a transação deletada na Pluggy conforme regra de estado) de forma assíncrona sem bloquear a requisição e responder `200 OK`.
10. WHEN um webhook válido é recebido para `item/error` THEN the system SHALL atualizar o `executionStatus` e o `lastErrorMessage` do item bancário para exibição na UI sem interromper outros itens.
11. IF a Pluggy retornar `429 Too Many Requests`, `5xx` ou timeout (> 15 segundos) durante uma sincronização de múltiplos itens THEN the system SHALL isolar a falha no item afetado, registrar `lastErrorMessage` e timestamp, concluir os demais itens sem rollback dos já sincronizados e retornar erro RFC 9457 claro (`502 Bad Gateway` / `504 Gateway Timeout` / `429 Too Many Requests`) em chamadas manuais para um único item.

**Independent Test**: Executar sincronização simulando paginação multi-página em `GET /v2/transactions` + `GET /bills`, reexecutar a mesma sincronização confirmando contagem zero de duplicatas, e enviar um webhook assinado com HMAC-SHA256 válido (aceito `200`) e outro adulterado/expirado (rejeitado `401`).

---

### P1: Visão de Contas Bancárias, Saldos e Detalhamento de Cartões/Faturas ⭐ MVP

**User Story**: Como usuário do Lumo, quero visualizar minhas contas bancárias com saldos atualizados e inspecionar o limite, vencimento e todas as compras detalhadas de cada fatura dos meus cartões de crédito, para acompanhar meus gastos no cartão sem poluir o orçamento mensal.

**Why P1**: Como o orçamento mensal recebe apenas a fatura consolidada, a tela de Contas e Cartões é onde o usuário confere saldos bancários e audita cada compra do cartão.

**Acceptance Criteria**:

1. WHEN um usuário autenticado acessa o menu lateral do Lumo (desktop e mobile) THEN the system SHALL exibir o item de navegação `Open Finance` direcionando para `/open-finance`, com abas internas para `Contas e Cartões`, `Caixa de Entrada`, `Categorias Pluggy` e `Conexões`, exibindo na aba `Caixa de Entrada` um badge numérico quando houver itens em `PENDING_REVIEW`.
2. WHEN o usuário abre a aba `Contas e Cartões` com contas sincronizadas THEN the system SHALL exibir o saldo total consolidado das contas correntes/poupança ativas, a lista de contas `BANK` (instituição, nome/apelido, tipo, saldo, beneficiário padrão, última sincronização, toggle de incluir na Inbox) e a lista de cartões `CREDIT_CARD` (instituição, nome/apelido, limite total, limite disponível, fatura atual, data de fechamento e vencimento) ordenados alfabeticamente por instituição e nome.
3. WHEN o usuário edita configurações de uma conta ou cartão (apelido, `defaultBeneficiaryId` ou flag `syncToInbox`) THEN the system SHALL persistir as alterações via `PATCH /api/v1/open-finance/accounts/{accountId}` e aplicar imediatamente o novo beneficiário padrão aos itens `PENDING_REVIEW` da Inbox dessa conta.
4. WHEN o usuário seleciona um cartão de crédito na aba `Contas e Cartões` THEN the system SHALL exibir o painel/detalhe do cartão com seletor de faturas (fatura `Aberta` primeiro seguida das faturas fechadas em ordem decrescente de vencimento), resumo da fatura selecionada (valor total, status `Aberta`/`Fechada`/`Paga`, data de vencimento e link para o lançamento vinculado no `MonthlyBudget` se existir) e a tabela/lista de compras detalhadas daquela fatura com data, descrição, categoria Pluggy, parcela (`N/M` quando presente) e valor.
5. WHEN o usuário digita no campo de busca dentro do detalhe de uma fatura de cartão THEN the system SHALL filtrar as compras exibidas por descrição ou estabelecimento de forma case-insensitive e sem diferenciação de acentos, mantendo o total filtrado visível.
6. WHILE não houver nenhuma conexão Pluggy cadastrada na aba `Contas e Cartões` THEN the system SHALL exibir um estado vazio orientando o usuário a cadastrar suas credenciais do Meu Pluggy com botão de ação direta para a aba `Conexões`.
7. WHILE a lista de contas ou detalhe da fatura estiver carregando ou falhar THEN the system SHALL exibir indicador de carregamento (skeleton/spinner) ou estado de erro com botão `Tentar novamente`, sem erros no console e sem overflow horizontal em `390px` (mobile) e `1280px` (desktop).

**Independent Test**: Abrir `/open-finance` em `1280px` e `390px` com contas `CHECKING_ACCOUNT` e `CREDIT_CARD` sincronizadas, alterar o beneficiário padrão de uma conta, abrir o detalhe do cartão, alternar entre fatura aberta e fatura fechada e filtrar compras pela busca.

---

### P1: Caixa de Entrada (Inbox) — Revisão, Importação, Conciliação e Fatura Consolidada ⭐ MVP

**User Story**: Como usuário do Lumo, quero revisar movimentações bancárias e faturas consolidadas na Caixa de Entrada, podendo importar como novos lançamentos, conciliar com lançamentos/recorrências já previstos no orçamento ou ignorar itens duplicados, para manter o `MonthlyBudget` fiel ao banco sem trabalho manual repetitivo.

**Why P1**: É a ponte entre o Open Finance e o núcleo de orçamento mensal do Lumo, resolvendo a dor principal sem causar duplicidade.

**Acceptance Criteria**:

1. WHEN transações de contas `BANK` com `amount > 0` ou faturas de `CREDIT_CARD` com `totalAmount > 0` são sincronizadas para contas com `syncToInbox = true` THEN the system SHALL criar itens na Inbox em status `PENDING_REVIEW` (um item por transação de conta bancária e **um único item consolidado por fatura** de cartão direcionado ao mês de competência de `dueDate`), ordenados por data decrescente.
2. WHEN o usuário abre a aba `Caixa de Entrada` THEN the system SHALL permitir filtrar itens por status (`Pendentes`, `Importados`, `Conciliados`, `Ignorados`), por conta/cartão, por origem (`Conta Bancária` ou `Fatura de Cartão`), por mês de competência e por texto de busca, exibindo descrição (truncada para sugestão em até 140 caracteres), data/vencimento, conta, categoria sugerida, beneficiário padrão, valor e badges de contexto (`Pendente no banco` para transações `PENDING`, `Fatura Aberta` para faturas `OPEN` e `Possível pagamento de fatura / transferência interna` quando detectado pela heurística).
3. WHEN o usuário clica em `Importar` em um item `PENDING_REVIEW` da Inbox THEN the system SHALL abrir um modal pré-preenchido com mês de competência alvo (data da transação para `BANK`; mês do `dueDate` para `CREDIT_CARD`), tipo (`EXPENSE`/`INCOME`), descrição, valor, categoria sugerida (via De/Para Pluggy → Lumo), `beneficiaryId` (beneficiário padrão da conta), `originId` (opcional para `INCOME`), `dueDate` e status inicial (`SETTLED` com `paymentDate` real para transação bancária `POSTED` ou fatura `PAID`; `PENDING` para transação bancária `PENDING` ou fatura `CLOSED`; `ESTIMATED` para fatura `OPEN`), permitindo editar qualquer campo antes de confirmar.
4. WHEN o usuário confirma a importação de um item da Inbox para um mês cujo `MonthlyBudget` ainda não existe THEN the system SHALL informar no modal que o orçamento do mês será criado automaticamente, criar o `MonthlyBudget` (materializando suas recorrências elegíveis conforme `AD-006`), criar a `Transaction` vinculada e transicionar o item da Inbox para `IMPORTED` de forma atômica.
5. WHEN o usuário clica em `Conciliar` em um item `PENDING_REVIEW` da Inbox THEN the system SHALL listar os lançamentos candidatos do `MonthlyBudget` do mês correspondente (priorizando mesmo `type`, status `ESTIMATED`/`PENDING` e proximidade de valor/data, além de permitir escolher qualquer lançamento do mês) e, ao confirmar, atualizar o lançamento escolhido com o valor real e o status alvo (`SETTLED` com `paymentDate` real para transação bancária `POSTED` ou fatura `PAID`; `PENDING` para transação bancária `PENDING` ou fatura `CLOSED`; `ESTIMATED` para fatura `OPEN`), vincular o registro Open Finance àquela `Transaction` e transicionar o item da Inbox para `RECONCILED`.
6. WHILE uma fatura de cartão em status `OPEN` estiver vinculada (`IMPORTED` ou `RECONCILED`) a uma `Transaction` no `MonthlyBudget` cujo status atual seja `ESTIMATED` THEN WHEN uma nova sincronização detectar alteração no valor da fatura aberta ou seu fechamento (`CLOSED`), the system SHALL atualizar automaticamente o `amount` da `Transaction` vinculada (e transicionar para `PENDING` ao fechar, se aplicável), nunca alterando uma `Transaction` que já esteja em status `SETTLED`.
7. WHEN o usuário seleciona múltiplos itens `PENDING_REVIEW` na Inbox e aciona `Importar selecionados` ou `Ignorar selecionados` THEN the system SHALL processar o lote atomicamente por item, retornando contagem de itens efetivados e eventuais erros individuais sem interromper os válidos.
8. WHEN o usuário clica em `Ignorar` em um item `PENDING_REVIEW` THEN the system SHALL transicionar o item para `IGNORED`; e WHEN o usuário clica em `Restaurar` em um item `IGNORED` THEN the system SHALL devolvê-lo para `PENDING_REVIEW`.
9. IF um usuário tentar importar ou conciliar um item da Inbox que já esteja em `IMPORTED` ou `RECONCILED` THEN the system SHALL rejeitar a operação com `409 Conflict` em `application/problem+json` impedindo duplicação no `MonthlyBudget`.
10. WHEN uma `Transaction` no `MonthlyBudget` vinculada a um item da Inbox é excluída pelo usuário na tela de orçamento THEN the system SHALL limpar o vínculo e retornar o item correspondente da Inbox para `PENDING_REVIEW` (se o registro bancário ainda existir), permitindo nova importação ou descarte.

**Independent Test**: Sincronizar 2 transações de conta corrente (uma nova e uma correspondente a uma recorrência `ESTIMATED` existente), 1 débito de pagamento de fatura e 1 fatura aberta de cartão; na Inbox, importar a primeira, conciliar a segunda (verificando mudança para `SETTLED` com valor real), ignorar o pagamento da fatura, importar a fatura aberta como `ESTIMATED`, re-sincronizar com novo valor da fatura aberta e verificar atualização automática no `MonthlyBudget`.

---

### P1: Mapeamento Configurável de Categorias Pluggy → Categorias Lumo ⭐ MVP

**User Story**: Como usuário do Lumo, quero configurar o mapeamento entre as categorias da Pluggy e as minhas categorias do Lumo, para que os itens na Caixa de Entrada já cheguem categorizados de acordo com a minha organização financeira.

**Why P1**: O usuário solicitou sugestão automática de categoria via mapeamento configurável já no MVP para agilizar a revisão na Inbox.

**Acceptance Criteria**:

1. WHEN o sistema inicializa ou o usuário aciona `Atualizar categorias Pluggy` na aba `Categorias Pluggy` THEN the system SHALL disponibilizar o catálogo de categorias Pluggy (`pluggyCategoryId`, `description`, `descriptionTranslated` em PT-BR) sincronizado de `GET /categories` (com cache local no banco) e semeado com mapeamentos padrão para as categorias iniciais do Lumo (ex.: Alimentação, Moradia, Transporte, Saúde, Educação, Lazer, Salário).
2. WHEN o usuário cria ou atualiza um mapeamento vinculando uma `pluggyCategoryId` a uma `Category` ativa do Lumo via `PUT /api/v1/open-finance/category-mappings/{pluggyCategoryId}` THEN the system SHALL persistir o mapeamento e passar a sugerir essa categoria imediatamente para todos os itens `PENDING_REVIEW` correspondentes na Inbox, sem modificar `Transaction` já importadas ou conciliadas.
3. WHEN o usuário remove um mapeamento ou desativa/exclui a categoria do Lumo associada THEN the system SHALL limpar o vínculo de mapeamento (exibindo apenas a categoria original da Pluggy como dica na Inbox) sem falhar na listagem da Inbox.
4. WHEN o usuário busca na aba `Categorias Pluggy` THEN the system SHALL filtrar em tempo real por nome traduzido em PT-BR, nome em inglês ou categoria Lumo mapeada.

**Independent Test**: Mapear a categoria Pluggy `Supermercados` para uma categoria personalizada do Lumo na aba `Categorias Pluggy`, abrir a aba `Caixa de Entrada` e verificar que uma transação bancária com `categoryId` de Supermercados vem pré-preenchida com a categoria personalizada no modal de importação.

---

## Edge Cases

- IF a variável de ambiente `LUMO_OPEN_FINANCE_ENCRYPTION_KEY` estiver ausente ou com menos de 32 bytes em perfil `%prod` ao cadastrar, atualizar ou ler uma credencial Pluggy THEN the system SHALL manter os demais módulos do Lumo operacionais e rejeitar a operação Open Finance com `503 Service Unavailable` em `application/problem+json` (além de exibir aviso na aba `Conexões`), sem nunca armazenar segredos em texto claro.
- IF o banco retornar uma transação bancária com `amount == 0` ou uma fatura aberta com `totalAmount <= 0` THEN the system SHALL persistir o registro no espelho bancário/tela do cartão e não criar item importável na Inbox (evitando violação da invariante `amount > 0` de `Transaction`).
- IF a descrição vinda da Pluggy exceder 140 caracteres THEN the system SHALL preservar a descrição completa no espelho Open Finance e truncar a sugestão pré-preenchida para `Transaction.description` em 140 caracteres com trim.
- IF a Pluggy enviar um webhook `transactions/deleted` para uma transação que ainda está em `PENDING_REVIEW` ou `IGNORED` na Inbox THEN the system SHALL remover ou marcar o item bancário como excluído no espelho; IF a transação já estiver `IMPORTED` ou `RECONCILED` THEN the system SHALL preservar a `Transaction` no `MonthlyBudget` intacta e registrar sinalização informativa no espelho.
- IF uma compra de cartão mudar de `billId == null` (fatura aberta) para um `billId` definitivo ao fechar a fatura THEN the system SHALL atualizar o vínculo da transação para a fatura fechada sem duplicar a compra no detalhamento do cartão e transicionar o registro consolidado da fatura de `OPEN` para `CLOSED` preservando o vínculo existente com o `MonthlyBudget`.
- IF a Pluggy retornar erro `LIST_ITEMS_FEATURE_NOT_ENABLED` ao operar com conta gratuita do Meu Pluggy THEN the system SHALL nunca depender de listagem global `GET /items`, consultando apenas os `itemId`s explícitos vinculados no Lumo via `GET /items/{itemId}`.
- IF o usuário fechar o modal do `pluggy-connect-sdk` sem concluir a autorização (`onClose` sem `onSuccess`) ou ocorrer erro no widget (`onError`) THEN the system SHALL exibir feedback claro não destrutivo na UI e não criar nenhum item órfão no banco.
- IF uma sincronização detectar mais de 500 transações em uma conta THEN the system SHALL percorrer todas as páginas do cursor `after` de `GET /v2/transactions` com limite defensivo de segurança (máximo de 20 páginas / 10.000 transações por execução) para proteger memória na VPS de 1 GB RAM (`AD-013`).

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| OF-01 | P1: Credenciais Pluggy e Conexão de Itens (cadastro, validação `/auth` e criptografia AES-256-GCM) | Tasks (T1, T3, T6, T7, T8, T9, T10, T13, T19, T25, T32) | In Tasks |
| OF-02 | P1: Credenciais Pluggy e Conexão de Itens (edição preservando segredos e máscara na API) | Tasks (T13, T19, T25, T32) | In Tasks |
| OF-03 | P1: Credenciais Pluggy e Conexão de Itens (exibição da URL de Webhook e status do segredo) | Tasks (T13, T19, T25, T32) | In Tasks |
| OF-04 | P1: Credenciais Pluggy e Conexão de Itens (vínculo manual de `itemId` com deduplicação) | Tasks (T3, T14, T19, T25, T32) | In Tasks |
| OF-05 | P1: Credenciais Pluggy e Conexão de Itens (emissão de `connectToken` e Widget `pluggy-connect-sdk` para conectar/reautenticar) | Tasks (T9, T13, T19, T22, T25, T32) | In Tasks |
| OF-06 | P1: Credenciais Pluggy e Conexão de Itens (exclusão com confirmação preservando `MonthlyBudget`) | Tasks (T13, T14, T19, T25, T32) | In Tasks |
| OF-07 | P1: Credenciais Pluggy e Conexão de Itens (proteção `lumo_access` em `/api/v1/open-finance/**`) | Tasks (T8, T19) | In Tasks |
| OF-08 | P1: Sincronização e Webhooks (cache/renovação de `apiKey` e sync de contas `BANK`/`CREDIT_CARD`) | Tasks (T1, T3, T6, T9, T14, T15) | In Tasks |
| OF-09 | P1: Sincronização e Webhooks (sync paginado de transações via `GET /v2/transactions` com cursor `after` e `dateFrom`) | Tasks (T9, T15) | In Tasks |
| OF-10 | P1: Sincronização e Webhooks (sync de faturas `GET /bills`, `GET /bills/{id}/transactions` e consolidação da fatura aberta) | Tasks (T4, T9, T15) | In Tasks |
| OF-11 | P1: Sincronização e Webhooks (deduplicação idempotente e controle de concorrência por item) | Tasks (T1, T4, T10, T12, T15) | In Tasks |
| OF-12 | P1: Sincronização e Webhooks (sync manual com cooldown de 5 min para `PATCH /items/{id}` e resumo de resultado) | Tasks (T3, T15, T19) | In Tasks |
| OF-13 | P1: Sincronização e Webhooks (recebimento de Webhook Pluggy com validação `X-Pluggy-Signature` HMAC-SHA256 e janela de 5 min) | Tasks (T6, T8, T12, T16, T19) | In Tasks |
| OF-14 | P1: Sincronização e Webhooks (isolamento de falhas parciais, tratamento de `429`/`5xx`/timeout e eventos `item/error`) | Tasks (T7, T8, T9, T15, T16, T19) | In Tasks |
| OF-15 | P1: Visão de Contas e Cartões (navegação `/open-finance` com abas, badge de pendências e responsividade `390px`/`1280px`) | Tasks (T22, T23, T24, T32) | In Tasks |
| OF-16 | P1: Visão de Contas e Cartões (saldos consolidados, lista de contas/cartões e edição de apelido/`defaultBeneficiaryId`/`syncToInbox`) | Tasks (T11, T17, T20, T23, T26, T32) | In Tasks |
| OF-17 | P1: Visão de Contas e Cartões (detalhe de cartão com seletor de faturas, lista de compras com parcelas `N/M` e busca sem acentos) | Tasks (T11, T17, T20, T27, T32) | In Tasks |
| OF-18 | P1: Visão de Contas e Cartões (estados vazio, loading e erro com retry) | Tasks (T24, T26, T27, T32) | In Tasks |
| OF-19 | P1: Caixa de Entrada (Inbox) (geração de itens `PENDING_REVIEW` por transação `BANK` e por fatura consolidada `CREDIT_CARD` com filtros e badges heurísticos) | Tasks (T4, T5, T11, T18, T21, T23, T28, T32) | In Tasks |
| OF-20 | P1: Caixa de Entrada (Inbox) (importação como nova `Transaction` com criação automática de `MonthlyBudget` quando ausente) | Tasks (T18, T21, T29, T32) | In Tasks |
| OF-21 | P1: Caixa de Entrada (Inbox) (conciliação com lançamento existente no `MonthlyBudget`, incluindo recorrências e baixa `SETTLED`) | Tasks (T5, T18, T21, T30, T32) | In Tasks |
| OF-22 | P1: Caixa de Entrada (Inbox) (atualização automática de valor/fechamento de fatura aberta vinculada a `Transaction` `ESTIMATED`, nunca tocando `SETTLED`) | Tasks (T4, T15, T21, T30, T32) | In Tasks |
| OF-23 | P1: Caixa de Entrada (Inbox) (ações em lote de importar/ignorar, restaurar ignorado, bloqueio `409` de reimportação e retorno à Inbox ao excluir `Transaction`) | Tasks (T4, T6, T12, T18, T21, T28, T32) | In Tasks |
| OF-24 | P1: Mapeamento de Categorias (sincronização/cache `GET /categories` PT-BR, seed padrão e CRUD de De/Para Pluggy → Lumo com busca) | Tasks (T2, T9, T10, T11, T17, T20, T31, T32) | In Tasks |

**ID format:** `OF-NN`

**Status values:** Pending → In Design → In Tasks → Implementing → Verified

**Coverage:** 24 total, 24 mapped to tasks, 0 unmapped ✅

---

## Sources

- `.specs/features/10-pluggy-open-finance/context.md` — decisões de produto confirmadas pelo usuário (Inbox, fatura consolidada com fatura aberta `ESTIMATED`, múltiplas credenciais + Widget `pluggy-connect-sdk`, Webhooks no MVP, mapeamento de categorias e beneficiário padrão, pivô de PDF/OFX).
- `.specs/STATE.md` (`AD-001` a `AD-014`) — invariantes arquiteturais do Lumo (`domain` puro, agregados independentes, status neutro, recorrências, ZardUI, auth cookies, VPS 1 GB RAM, Beneficiário e Origem).
- Documentação oficial Pluggy API (`https://docs.pluggy.ai`) — endpoints `POST /auth`, `POST /connect_token`, `GET /items/{id}`, `PATCH /items/{id}`, `GET /accounts`, `GET /v2/transactions` (substituindo `GET /transactions` descontinuado em 31/12/2026), `GET /bills`, `GET /bills/{billId}/transactions`, `GET /categories`, assinatura de Webhooks `X-Pluggy-Signature` (`HMAC-SHA256`), `pluggy-connect-sdk`.
- Guia oficial Meu Pluggy (`https://meu.pluggy.ai/api-guide`) — limites e fluxo do plano pessoal gratuito (até 5 conexões por conta, conector `MeuPluggy`, restrição `LIST_ITEMS_FEATURE_NOT_ENABLED`).

---

## Success Criteria

- [ ] Usuário conecta uma ou mais contas Meu Pluggy (por `itemId` manual ou Widget `pluggy-connect-sdk`) e visualiza contas, saldos e faturas no Lumo em menos de 3 minutos.
- [ ] Reexecutar sincronizações manuais ou receber webhooks duplicados produz zero duplicatas em `bank_accounts`, `bank_transactions`, `credit_card_bills` e `transactions`.
- [ ] Importar ou conciliar itens da Inbox (incluindo faturas consolidadas de cartão) atualiza corretamente os totais Previsto e Realizado do `MonthlyBudget` sem nunca sobrescrever lançamentos `SETTLED`.
- [ ] Nenhum segredo (`clientSecret`, `webhookSecret`, `apiKey`) é exposto em respostas HTTP, logs ou armazenado em texto claro no banco de dados.
- [ ] Todas as telas de `/open-finance` funcionam sem erros de console nem overflow horizontal em desktop (`1280px`) e mobile (`390px`).
