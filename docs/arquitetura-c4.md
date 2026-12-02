# Arquitetura e Diagramas C4

## 1. Diagrama de Contexto (C1)

```mermaid
flowchart LR
  User["Usuário (Desktop / Mobile)"] --> Lumo["Lumo (Controle Financeiro Pessoal/Familiar)"]
```

## 2. Diagrama de Containers (C2)

```mermaid
flowchart TB
  SPA["Frontend SPA — Angular v22 + ZardUI (100% MIT) + Tailwind CSS v4 + Pluggy Connect SDK"] -->|HTTP JSON + HttpOnly Cookies /api/v1| API["Backend API — Java 25 + Quarkus 3.33 LTS"]
  API -->|OAuth 2.0 + PKCE / JWKS RS256| Google["Google Identity"]
  API -->|REST X-API-KEY + Connect Token| Pluggy["Pluggy API / Meu Pluggy (Open Finance Brasil)"]
  Pluggy -->|Webhooks HTTPS + HMAC-SHA256| API
  API -->|JDBC / Liquibase| DB[("PostgreSQL 17 (lumo_db)")]
```

## 3. Componentes e Camadas (C3)

```mermaid
flowchart TD
  FILTER["infrastructure.auth (AuthRequestFilter + AuthResource + GoogleOAuthHttpClient + JwtTokenService)"] --> REST["infrastructure.web (Jakarta REST + Open Finance Resources + RFC 9457 Mapper)"]
  FILTER --> CMD["application (@Command Use Cases — Financeiro, Auth & Open Finance)"]
  REST --> CMD
  REST --> QRY["application (@Query Use Cases)"]
  CMD --> DOM["domain (Pure Java Aggregates, VOs, Repository Ports, Heuristic & Scorer)"]
  CMD --> OFINFRA["infrastructure.openfinance (PluggyHttpClient, AesGcmSecretCipherAdapter, HmacWebhookVerifier, AsyncSyncDispatcher)"]
  QRY --> RMP["application (BudgetReadModelPort, TransactionQueryPort, OpenFinanceReadModelPort)"]
  DOM -.->|implemented by| JPA["infrastructure.persistence (JPA Adapters)"]
  RMP -.->|implemented by| SQL["infrastructure.persistence (SQL Read Models)"]
  JPA --> DB[("PostgreSQL 17")]
  SQL --> DB
```

### Fronteiras Verificadas por ArchUnit (`CleanArchitectureArchTest`)
- `domain..` não acessa `io.quarkus..`, `jakarta..`, `org.hibernate..`, `com.fasterxml..`, `application..` nem `infrastructure..`.
- `application..` não acessa `infrastructure..`, `jakarta.persistence..` nem `jakarta.ws.rs..`.
- `@Command` e `@Query` só podem ser usados em `..application..`.
- Nenhum `AggregateRoot` em `..domain..` pode possuir anotações JPA (`@Entity`, `@Table`).

## 4. Arquitetura do Frontend (`AD-009`, `AD-010`, `AD-012`)

```mermaid
flowchart LR
  Shell["AppShellComponent (h-dvh Sticky Dark Sidebar + Collapsible w-20 Rail + UserProfilePopoverComponent + ThemeSelectorComponent + AppFooterComponent + <app-lumo-logo>)"] --> Dash["/dashboard — DashboardPageComponent (KPIs Previsto/Recebido/Pago + Controles Mobile Lado a Lado + 4 <z-chart-container> shadcn Charts)"]
  Shell --> Budgets["/budgets — BudgetListPageComponent"]
  Shell --> Detail["/budgets/:id — BudgetDetailPageComponent (Botão Voltar Responsivo + 3 KPIs com Tooltip Previsto + Filtros 2 Colunas Mobile + Tabela Status 1-clique)"]
  Shell --> Rec["/recurrences — RecurrencesPageComponent (Cards em 3 zonas + Ações compactas com [zTooltip])"]
  Shell --> Cat["/catalog — CatalogPageComponent"]
  Shell --> OF["/open-finance — OpenFinancePageComponent (Abas: Contas e Cartões + Drawer de Faturas, Caixa de Entrada com Importar/Conciliar/Lote, Conexões Pluggy + Widget SDK, Categorias Pluggy)"]
  Shell --> ZUI["shared/ui/ — ZardUI Primitives (z-button, z-dialog/z-confirm-dialog bottom-sheet mobile, z-toast-viewport, z-select viewport-fixed sem auto-foco, z-date-picker/z-month-picker PT-BR, zTooltip touch+clamping, z-input-number)"]
  Shell --> Theme["ThemeService (system | light | dark + matchMedia + localStorage + cross-tab sync)"]
  Dash --> Store["BudgetsStoreService (Signals)"]
  Budgets --> Store
  Detail --> Store
  OF --> OFStore["OpenFinanceStoreService (Signals) + PluggyConnectWidgetService"]
  Dash --> Palette["chart-palette.ts (LUMO_CHART_PALETTE 10 cores sem verde)"]
```
