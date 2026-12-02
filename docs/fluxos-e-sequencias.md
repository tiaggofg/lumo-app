# Fluxos e Diagramas de Sequência

## 1. Autenticação Google OAuth 2.0 (PKCE) e Renovação Silenciosa (`AD-011`)

```mermaid
sequenceDiagram
  actor U as Usuário
  participant FE as Angular SPA (/login & authInterceptor)
  participant API as AuthResource / AuthRequestFilter
  participant G as Google OAuth 2.0 / JWKS
  participant DB as PostgreSQL

  U->>FE: Clica em "Entrar com Google"
  FE->>API: GET /api/v1/auth/google/login?returnUrl=/budgets
  API-->>U: 302 Google Auth + cookie lumo_oauth_state (5m, HMAC-SHA256)
  U->>G: Aprova conta Google
  G-->>API: GET /api/v1/auth/google/callback?code=...&state=...
  API->>G: Troca code + code_verifier e valida id_token via JWKS RS256
  API->>DB: Upsert User (google_sub) + INSERT RefreshSession (SHA-256, 30d)
  API-->>FE: 302 /budgets + Set-Cookie lumo_access (15m) + lumo_refresh (30d)
  Note over FE,API: Após 15m, authInterceptor intercepta 401 e dispara 1 POST /api/v1/auth/refresh single-flight
```

## 2. Criação de Orçamento Mensal + Materialização Automática

```mermaid
sequenceDiagram
  actor U as Usuário
  participant FE as Angular SPA
  participant API as BudgetResource
  participant UC as CreateMonthlyBudgetUseCase
  participant MAT as RecurringMaterializationService
  participant DB as PostgreSQL

  U->>FE: Criar orçamento (YYYY-MM)
  FE->>API: POST /api/v1/budgets
  API->>UC: execute("2026-11")
  UC->>DB: Persistir MonthlyBudget (UNIQUE competence_month)
  UC->>MAT: materializeAllEligibleForBudget(budget)
  MAT->>DB: Buscar recorrências ativas e gravar Transactions elegíveis
  UC->>DB: Consultar resumo via BudgetReadModelPort
  API-->>FE: 201 Created (id, materializedCount, summary)
  FE-->>U: Redireciona para /budgets/:id
```

## 3. Confirmação de Estimativa + Atualização Opcional de Template

```mermaid
sequenceDiagram
  actor U as Usuário
  participant FE as Angular SPA
  participant API as TransactionResource
  participant UC as ConfirmEstimateUseCase
  participant DB as PostgreSQL

  U->>FE: Confirmar valor real (ex: Água R$ 195,64)
  FE->>API: PATCH /api/v1/transactions/{id}/confirm-estimate
  API->>UC: execute(amount, targetStatus, updateRecurringTemplate)
  UC->>DB: Atualizar Transaction (amount + status + paymentDate se SETTLED)
  opt updateRecurringTemplate == true
    UC->>DB: Atualizar valor padrão em RecurringTransaction
  end
  API-->>FE: 200 OK
  FE-->>U: Atualiza lista e cards Previsto vs. Realizado
```

## 4. Open Finance (Pluggy / Meu Pluggy): Sync Incremental, Fatura Aberta e Caixa de Entrada (`AD-013`)

```mermaid
sequenceDiagram
  actor U as Usuário
  participant FE as Angular SPA (/open-finance)
  participant API as Open Finance Resources
  participant SYNC as SyncBankItemUseCase
  participant PLG as Pluggy API (api.pluggy.ai)
  participant DB as PostgreSQL

  Note over PLG,API: Gatilho via Webhook HMAC-SHA256 (POST /webhooks/pluggy/{id}) ou clique em "Sincronizar agora"
  FE->>API: POST /api/v1/open-finance/items/{id}/sync
  API->>SYNC: syncItem(bankItemId, allowRemoteRefresh=true)
  SYNC->>PLG: PATCH /items/{id} (fallback GET /items/{id} se 403 no Meu Pluggy)
  SYNC->>PLG: GET /accounts?itemId=...
  loop Para cada conta de cartão de crédito
    SYNC->>PLG: GET /bills?accountId=... (e /bills/{id}/transactions com fallback 403/404)
    SYNC->>PLG: GET /v2/transactions?accountId=...&dateFrom=... (paginação cursor `after`)
    SYNC->>SYNC: Separa parcelas futuras (date > openDueDate) e calcula fatura OPEN = balance - parcelasFuturas
    SYNC->>DB: Upsert CreditCardBill + atualiza Transaction ESTIMATED vinculada (OF-22)
  end
  loop Para cada conta bancária
    SYNC->>PLG: GET /v2/transactions?accountId=...&dateFrom=... (overlap 7 dias)
    SYNC->>SYNC: Aplica InboxHeuristicClassifier (pagamento de fatura / transferência entre contas)
    SYNC->>DB: Upsert BankTransaction preservando IMPORTED / RECONCILED / IGNORED
  end
  API-->>FE: 200 SyncSummary
  U->>FE: Revisa Caixa de Entrada (Importar, Conciliar ou Ignorar)
  FE->>API: POST /api/v1/open-finance/inbox/{sourceType}/{id}/import|reconcile
  API->>DB: Cria/vincula Transaction no orçamento mensal correspondente
```
