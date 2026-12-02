# Pluggy Open Finance Context

**Gathered:** 2026-12-01
**Spec:** `.specs/features/10-pluggy-open-finance/spec.md`
**Status:** Ready for design

---

## Feature Boundary

Integrar o Lumo à infraestrutura Open Finance Brasil da Pluggy (compatível com o fluxo gratuito pessoal do **Meu Pluggy**, `meu.pluggy.ai`, via `https://api.pluggy.ai`) para sincronizar contas correntes/poupança, cartões de crédito, faturas e extratos bancários em tempo real (Webhooks) e sob demanda (sincronização manual), alimentando uma **Caixa de Entrada (Inbox)** de revisão, importação e conciliação com o `MonthlyBudget`, pivotando definitivamente da ideia anterior de leitura de arquivos PDF/CSV/OFX.

---

## Implementation Decisions

### 1. Fluxo de entrada no Orçamento Mensal (Caixa de Entrada / Inbox)

- Decisão do usuário: *"Caixa de entrada (Inbox de revisão): transações do banco ficam em uma área própria e o usuário decide em lote ou individualmente se importa como nova, concilia com um lançamento existente (ex.: baixa recorrência) ou ignora"*.
- Transações bancárias e faturas sincronizadas são persistidas em um espelho próprio de Open Finance e nunca criam nem alteram `Transaction` no `MonthlyBudget` automaticamente sem ação explícita do usuário (exceto atualização controlada de valor estimado de fatura aberta já vinculada a um lançamento `ESTIMATED`, conforme decisão 2).
- Cada item pendente na Inbox suporta três ações: **Importar como novo lançamento**, **Conciliar com lançamento existente** do orçamento do mês, ou **Ignorar** (com opção de desfazer). Importação e descarte suportam ação individual e em lote.

### 2. Cartão de Crédito (Fatura consolidada + detalhamento na tela do cartão)

- Decisão do usuário: *"Fatura consolidada como 1 lançamento único no orçamento do mês de vencimento (mantendo o detalhamento das compras apenas na tela do cartão)"*.
- Decisão do usuário sobre fatura aberta vs. fechada: *"Permitir importar/conciliar tanto faturas fechadas (PENDING/SETTLED) quanto a fatura aberta atual (como ESTIMATED atualizável até o fechamento), mantendo o extrato detalhado na tela do cartão"*.
- Compras individuais de cartão de crédito ficam visíveis na tela dedicada de Contas e Cartões (filtráveis por fatura, busca e categoria, exibindo parcelas `N/M`), sem poluir o `MonthlyBudget`.
- Cada fatura (`OPEN`, `CLOSED` ou `PAID`) gera um único item consolidado na Inbox direcionado ao `MonthlyBudget` da competência de vencimento (`dueDate`).
- Fatura aberta (`OPEN`) vinculada a uma `Transaction` em status `ESTIMATED` tem seu valor atualizado automaticamente nas sincronizações subsequentes até o fechamento; uma `Transaction` já `SETTLED` nunca é sobrescrita automaticamente.
- Débitos em conta corrente identificados como provável pagamento de fatura ou transferência interna recebem indicação visual na Inbox para facilitar ignorar ou conciliar sem dupla contagem.

### 3. Credenciais e conexão com Meu Pluggy (UI + Widget `pluggy-connect-sdk`)

- Decisão do usuário: *"Opção 2: Igual à Opção 1 + Widget pluggy-connect-sdk embutido no frontend para capturar itemId e reautenticar direto no Lumo"*.
- O Lumo permite cadastrar **1 ou mais credenciais Pluggy** pela UI (rótulo amigável, `clientId`, `clientSecret`, `webhookSecret` opcional), suportando múltiplas contas `meu.pluggy.ai` da mesma família (cada conta gratuita suporta até 5 bancos).
- Segredos (`clientSecret` e `webhookSecret`) são criptografados em repouso no PostgreSQL (`AES-256-GCM`) e nunca retornados em texto claro pela API.
- Para vincular bancos a uma credencial, o usuário pode tanto **colar um `itemId` manualmente** (copiado do Dashboard Pluggy) quanto abrir o **Pluggy Connect Widget** embutido no frontend (`pluggy-connect-sdk` usando `connectToken` emitido pelo backend), capturando o `itemId` no callback `onSuccess` e permitindo reautenticar itens (`updateItem`) em erro ou expirados.

### 4. Produtos bancários e estratégia de sincronização

- Decisão do usuário: *"Contas correntes/poupança + cartões de crédito/faturas com sincronização manual + Webhooks da Pluggy já no MVP (tempo real)"*.
- Escopo bancário do MVP: contas `BANK` (`CHECKING_ACCOUNT`, `SAVINGS_ACCOUNT`) e contas `CREDIT` (`CREDIT_CARD`) com suas faturas (`/bills`) e transações (`/v2/transactions` e `/bills/{billId}/transactions`).
- Sincronização sob demanda via botão manual (por item ou por conexão) e sincronização automática em tempo real via endpoint de Webhook da Pluggy validado por assinatura `X-Pluggy-Signature` (`HMAC-SHA256`).

### 5. Sugestão de Categoria e Beneficiário

- Decisão do usuário: *"Beneficiário padrão por conta bancária/cartão + sugestão automática de categoria (via mapeamento configurável Categoria Pluggy → Categoria Lumo) editável na Inbox antes de confirmar"*.
- Cada conta bancária ou cartão sincronizado permite definir um **Beneficiário padrão** (do catálogo `Beneficiaries`), pré-selecionado na Inbox.
- O Lumo sincroniza o catálogo de categorias da Pluggy (`GET /categories` com tradução PT-BR) e mantém uma tabela editável de mapeamento **Categoria Pluggy → Categoria Lumo**, pré-populada com correspondências iniciais para as categorias seed do Lumo.

### 6. Pivô estratégico (abandono de parsers de arquivos)

- Decisão do usuário na abertura da solicitação: *"Com isso a gente pivota da ideia de ler arquivos de faturas e extratos bancários."*
- Qualquer esforço de upload e parsing de arquivos PDF, CSV ou OFX de extratos e faturas fica permanentemente fora do roadmap ativo em favor do Open Finance via Pluggy.

### Agent's Discretion

- Estrutura visual exata das abas/sub-rotas dentro da seção `Open Finance` seguindo o design system ZardUI + Royal Indigo (`AD-009`, `AD-010`) e responsividade mobile/desktop (`08-mobile-ui-ux-polish`).
- Janela inicial padrão de histórico na primeira sincronização de um item (padrão escolhido: últimos 90 dias de transações via `dateFrom`, configurável em sincronizações manuais futuras se necessário).
- Heurística determinística de sugestão de candidatos à conciliação (mesmo mês de competência, mesmo tipo `EXPENSE`/`INCOME`, proximidade de valor e data) e de alerta visual de provável pagamento de fatura / transferência interna.
- Estratégia de cache em memória da `apiKey` temporária da Pluggy (renovação preventiva antes do TTL de 2h) e cooldown mínimo de 5 minutos para chamadas `PATCH /items/{id}`.

### Declined / Undiscussed Gray Areas → Assumptions

- Nenhuma área recusada pelo usuário. Defaults operacionais complementares (janela inicial de 90 dias, cooldown de `PATCH /items`, formato de chave de criptografia, validação de timestamp de webhook de 5 minutos) estão documentados na tabela **Assumptions & Open Questions** de `spec.md`.

---

## Specific References

- Documentação oficial Pluggy API (`https://docs.pluggy.ai`): autenticação `POST /auth`, `POST /connect_token`, `GET /items/{id}`, `PATCH /items/{id}`, `GET /accounts`, `GET /v2/transactions` (cursor `after` + `dateFrom`/`dateTo`), `GET /bills`, `GET /bills/{billId}/transactions`, `GET /categories`, webhooks `X-Pluggy-Signature` (`HMAC-SHA256`), widget `pluggy-connect-sdk`.
- Guia oficial Meu Pluggy (`https://meu.pluggy.ai/api-guide`): plano pessoal gratuito (até 5 conexões por conta, conector `MeuPluggy`, restrição de `GET /items` em massa).
- Arquitetura vigente do Lumo (`.specs/STATE.md` `AD-001` a `AD-014`).

---

## Deferred Ideas

- Sincronização de **Investimentos** (`/investments`) e **Empréstimos** (`/loans`).
- **Iniciação de Pagamentos Pix (ITP)** via Pluggy.
- **Job agendado diário** de fallback no backend (caso futuramente se deseje reconsulta periódica além de Webhooks + sync manual).
- **Regras automáticas de auto-importação/auto-conciliação** sem revisão manual na Inbox.
- **Categorização inteligente via LLM/ML** baseada em histórico de edições do usuário.
- **Isolamento multi-tenant por `Household`** (mantém workspace único compartilhado conforme `AD-011`).
