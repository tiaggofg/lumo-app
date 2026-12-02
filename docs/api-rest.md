# Referência da API REST

## Convenções Gerais
- **Base URL**: `/api/v1`
- **Formato**: `application/json`
- **OpenAPI / Swagger UI**: `/q/swagger-ui`
- **Health Check**: `/q/health`
- **Padrão de Erros**: RFC 9457 (`application/problem+json`) com `type`, `title`, `status`, `detail`, `instance` e `errors[]` (para validações `400`).

## Endpoints

### Autenticação (`/api/v1/auth`)
> Todos os demais endpoints `/api/v1/**` e `GET /api/v1/auth/me` exigem o cookie `HttpOnly` `lumo_access` válido (retornando `401 Unauthorized` em `application/problem+json` quando ausente/expirado).

| Método | Endpoint | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/auth/providers` | Público | Retorna `{ googleEnabled, devLoginEnabled }` conforme perfil ativo |
| `GET` | `/api/v1/auth/google/login` | Público | Gera `state` + PKCE `S256`, define `lumo_oauth_state` (5m) e redireciona `302` ao Google (`?returnUrl=`) |
| `GET` | `/api/v1/auth/google/callback` | Público | Valida `state`, troca `code`, verifica `id_token` via JWKS, faz upsert de `User`, emite `lumo_access` + `lumo_refresh` e redireciona `302` |
| `POST` | `/api/v1/auth/dev-login` | `%dev`/`%test` | Autentica usuário determinístico `dev@lumo.local` (`404` em `%prod`) |
| `POST` | `/api/v1/auth/refresh` | Cookie `lumo_refresh` | Rotaciona atomicamente a sessão (30 dias) e reemite cookies (`200`, `401`) |
| `POST` | `/api/v1/auth/logout` | Público | Revoga a `RefreshSession` atual e limpa `lumo_access` e `lumo_refresh` (`204`) |
| `GET` | `/api/v1/auth/me` | Autenticado | Retorna `{ id, email, name, avatarUrl }` do usuário autenticado (`200`, `401`) |

### Catálogo
| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/categories` | Lista categorias (`?type=&active=`) |
| `POST` | `/api/v1/categories` | Cria categoria (`201`, `400`, `409`) |
| `PUT` | `/api/v1/categories/{id}` | Atualiza categoria (`200`, `400`, `404`, `409`) |
| `PATCH` | `/api/v1/categories/{id}/status` | Ativa/desativa categoria (`200`, `404`) |
| `DELETE` | `/api/v1/categories/{id}` | Exclui categoria sem vínculos (`204`, `404`, `409`) |
| `GET` | `/api/v1/beneficiaries` | Lista beneficiários (`?active=`) |
| `POST` | `/api/v1/beneficiaries` | Cria beneficiário (`201`, `400`, `409`) |
| `PUT` | `/api/v1/beneficiaries/{id}` | Renomeia beneficiário (`200`, `400`, `404`, `409`) |
| `PATCH` | `/api/v1/beneficiaries/{id}/status` | Ativa/desativa beneficiário (`200`, `404`) |
| `DELETE` | `/api/v1/beneficiaries/{id}` | Exclui beneficiário sem vínculos (`204`, `404`, `409`) |

### Orçamentos Mensais
| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/budgets` | Lista orçamentos ordenados por competência DESC com resumo dinâmico |
| `POST` | `/api/v1/budgets` | Cria orçamento e materializa recorrências elegíveis (`201`, `400`, `409`) |
| `GET` | `/api/v1/budgets/{id}` | Detalhe com resumo Previsto/Realizado, contagens e breakdowns |
| `DELETE` | `/api/v1/budgets/{id}` | Exclui orçamento vazio (`204`, `404`, `409` se houver lançamentos) |

### Transações
| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/budgets/{budgetId}/transactions` | Lista filtrada (`?type=&status=&categoryId=&beneficiaryId=&originId=&search=`) |
| `POST` | `/api/v1/budgets/{budgetId}/transactions` | Cria lançamento manual (`originId` opcional para `INCOME`; `201`, `400`, `404`, `422`) |
| `PUT` | `/api/v1/transactions/{id}` | Atualiza lançamento (`monthlyBudgetId` imutável) |
| `PATCH` | `/api/v1/transactions/{id}/status` | Altera status (`SETTLED` preenche `paymentDate`; reversão limpa) |
| `PATCH` | `/api/v1/transactions/{id}/confirm-estimate` | Confirma valor de item `ESTIMATED` e opcionalmente atualiza recorrência |
| `DELETE` | `/api/v1/transactions/{id}` | Exclui lançamento (registra supressão se recorrente) |

### Recorrências
| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/recurring-transactions` | Lista regras (`?active=&type=&recurrenceType=`) |
| `POST` | `/api/v1/recurring-transactions` | Cria regra e materializa em orçamentos atuais/futuros |
| `PUT` | `/api/v1/recurring-transactions/{id}` | Atualiza regra com `propagateToOpenTransactions` opt-in |
| `PATCH` | `/api/v1/recurring-transactions/{id}/deactivate` | Desativa regra com `removeFutureOpenTransactions` opt-in |
| `PATCH` | `/api/v1/recurring-transactions/{id}/activate` | Reativa regra |
| `DELETE` | `/api/v1/recurring-transactions/{id}` | Exclui regra se nunca gerou transações (`204`, `409`) |

### Open Finance — Pluggy / Meu Pluggy (`/api/v1/open-finance`, `AD-015`)
> Todos os endpoints exigem cookie `lumo_access`, exceto `POST /api/v1/open-finance/webhooks/pluggy/{connectionId}` que autentica via assinatura `X-Pluggy-Signature` (`HMAC-SHA256`, tolerância de 5 min).

| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/open-finance/connections` | Lista conexões Pluggy (`encryptionConfigured`, `webhookUrl`, `hasWebhookSecret`, `items[]`; sem segredos) |
| `POST` | `/api/v1/open-finance/connections` | Valida via Pluggy `/auth`, criptografa segredos (`AES-256-GCM`) e cria conexão (`201`, `400`, `409`, `422`, `503`) |
| `PUT` | `/api/v1/open-finance/connections/{id}` | Atualiza conexão preservando segredos omitidos (`200`, `404`, `422`, `503`) |
| `DELETE` | `/api/v1/open-finance/connections/{id}` | Remove conexão e espelho Open Finance preservando `MonthlyBudget` (`204`, `404`) |
| `POST` | `/api/v1/open-finance/connections/{id}/connect-token` | Emite `connectToken` (opcional `?itemId=` para `updateItem`) |
| `POST` | `/api/v1/open-finance/connections/{id}/items` | Vincula `itemId` (`GET /items/{id}`) e executa sincronização inicial (`201`, `400`, `409`) |
| `DELETE` | `/api/v1/open-finance/items/{itemId}` | Remove item preservando `MonthlyBudget` (`204`, `404`) |
| `POST` | `/api/v1/open-finance/items/{itemId}/sync` | Sincroniza item sob demanda (cooldown 5m em `PATCH /items/{id}`, `409` se em andamento) |
| `POST` | `/api/v1/open-finance/sync` | Sincroniza todos os itens ativos com isolamento de falhas parciais |
| `POST` | `/api/v1/open-finance/webhooks/pluggy/{connectionId}` | Recebe webhooks Pluggy validados por `X-Pluggy-Signature` (`200`, `401`) |
| `GET` | `/api/v1/open-finance/overview` | Saldo bancário consolidado, contas `BANK`, cartões `CREDIT_CARD` e `pendingInboxCount` |
| `PATCH` | `/api/v1/open-finance/accounts/{accountId}` | Edita apelido (`customName`), `defaultBeneficiaryId` e `syncToInbox` |
| `GET` | `/api/v1/open-finance/accounts/{accountId}/credit-card` | Detalhe do cartão: faturas (`OPEN` primeiro) e compras filtráveis sem acentos (`?billId=&search=`) |
| `GET` | `/api/v1/open-finance/inbox` | Lista Caixa de Entrada filtrável (`?status=&accountId=&sourceType=&competenceMonth=&search=`) |
| `GET` | `/api/v1/open-finance/inbox/{sourceType}/{id}/candidates` | Candidatos ranqueados do `MonthlyBudget` para conciliação (`?competenceMonth=`) |
| `POST` | `/api/v1/open-finance/inbox/{sourceType}/{id}/import` | Importa item como nova `Transaction` criando `MonthlyBudget` se ausente (`201`, `409`) |
| `POST` | `/api/v1/open-finance/inbox/batch-import` | Importação em lote com isolamento de falhas individuais |
| `POST` | `/api/v1/open-finance/inbox/{sourceType}/{id}/reconcile` | Concilia item com `Transaction` existente atualizando valor, status e `paymentDate` |
| `PATCH` | `/api/v1/open-finance/inbox/{sourceType}/{id}/ignore` | Marca item `PENDING_REVIEW` como `IGNORED` |
| `POST` | `/api/v1/open-finance/inbox/batch-ignore` | Ignora lote de itens `PENDING_REVIEW` |
| `PATCH` | `/api/v1/open-finance/inbox/{sourceType}/{id}/restore` | Restaura item `IGNORED` para `PENDING_REVIEW` |
| `GET` | `/api/v1/open-finance/category-mappings` | Lista categorias Pluggy PT-BR e mapeamentos ativos (`?search=`) |
| `POST` | `/api/v1/open-finance/categories/sync` | Sincroniza catálogo `GET /categories` da Pluggy |
| `PUT` | `/api/v1/open-finance/category-mappings/{pluggyCategoryId}` | Cria/atualiza mapeamento Pluggy → categoria ativa do Lumo |
| `DELETE` | `/api/v1/open-finance/category-mappings/{pluggyCategoryId}` | Remove mapeamento (`204`, `404`) |
