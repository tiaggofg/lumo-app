# Arquitetura e Diagramas C4

## 1. Diagrama de Contexto (C1)

```mermaid
flowchart LR
  User["Usuário (Desktop / Mobile)"] --> Lumo["Lumo (Controle Financeiro Pessoal/Familiar)"]
```

## 2. Diagrama de Containers (C2)

```mermaid
flowchart TB
  SPA["Frontend SPA — Angular v22 + ZardUI (100% MIT) + Tailwind CSS v4"] -->|HTTP JSON + HttpOnly Cookies /api/v1| API["Backend API — Java 25 + Quarkus 3.33 LTS"]
  API -->|OAuth 2.0 + PKCE / JWKS RS256| Google["Google Identity"]
  API -->|JDBC / Liquibase| DB[("PostgreSQL 17 (lumo_db)")]
```

## 3. Componentes e Camadas (C3)

```mermaid
flowchart TD
  FILTER["infrastructure.auth (AuthRequestFilter + AuthResource + GoogleOAuthHttpClient + JwtTokenService)"] --> REST["infrastructure.web (Jakarta REST + RFC 9457 Mapper)"]
  FILTER --> CMD["application (@Command Use Cases — Financeiro & Auth)"]
  REST --> CMD
  REST --> QRY["application (@Query Use Cases)"]
  CMD --> DOM["domain (Pure Java Aggregates, VOs, Repository Ports)"]
  QRY --> RMP["application (BudgetReadModelPort, TransactionQueryPort, ShoppingListReadModelPort)"]
  DOM -.->|implemented by| JPA["infrastructure.persistence (JPA Adapters)"]
  RMP -.->|implemented by| SQL["infrastructure.persistence (SQL Read Models)"]
  JPA --> DB[("PostgreSQL 17")]
  SQL --> DB
```

### Fronteiras Verificadas por ArchUnit (`CleanArchitectureArchTest`)
- `domain..` não acessa `io.quarkus..`, `jakarta..`, `org.hibernate..`, `com.fasterxml..`, `application..` nem `infrastructure..`.
- `domain.shopping..` não acessa `domain.budget..`, `domain.transaction..`, `domain.recurrence..` nem `domain.catalog..` (`AD-015`).
- `application..` não acessa `infrastructure..`, `jakarta.persistence..` nem `jakarta.ws.rs..`.
- `@Command` e `@Query` só podem ser usados em `..application..`.
- Nenhum `AggregateRoot` em `..domain..` pode possuir anotações JPA (`@Entity`, `@Table`).

## 4. Arquitetura do Frontend (`AD-009`, `AD-010`, `AD-012`, `AD-015`)

```mermaid
flowchart LR
  Shell["AppShellComponent (h-dvh Sticky Dark Sidebar + Collapsible w-20 Rail + UserProfilePopoverComponent + ThemeSelectorComponent + AppFooterComponent + <app-lumo-logo>)"] --> Boot["AppBootSkeletonComponent (cold-start shell/login skeleton + aviso >2s)"]
  Shell --> Dash["/dashboard — DashboardPageComponent (KPIs Previsto/Recebido/Pago + Skeletons + Controles Mobile Lado a Lado + 4 <z-chart-container> shadcn Charts)"]
  Shell --> Budgets["/budgets — BudgetListPageComponent (Cards Skeleton)"]
  Shell --> Detail["/budgets/:id — BudgetDetailPageComponent (Card Único 2×2 Cartesiano Mobile + 3 KPIs Compactos Desktop + Filtros Recolhíveis + Lista Agrupada Receitas→Despesas + Skeletons)"]
  Shell --> Rec["/recurrences — RecurrencesPageComponent (Cards em 3 zonas + Skeletons + Ações compactas com [zTooltip])"]
  Shell --> Cat["/catalog — CatalogPageComponent (Skeletons por aba sem contagem (0))"]
  Shell --> ShopList["/shopping-lists — ShoppingListsPageComponent (Abas Ativas/Concluídas + Cards + Duplicar)"]
  Shell --> ShopDetail["/shopping-lists/:id — ShoppingListDetailPageComponent (Adição rápida Enter + Seções opcionais + Toggle otimista + Comprados recolhível)"]
  Shell --> ZUI["shared/ui/ — ZardUI Primitives (z-button, z-skeleton, z-dialog/z-confirm-dialog bottom-sheet mobile, z-toast-viewport, z-select viewport-fixed sem auto-foco, z-date-picker/z-month-picker PT-BR, zTooltip touch+clamping, z-input-number)"]
  Shell --> Theme["ThemeService (system | light | dark + matchMedia + localStorage + cross-tab sync)"]
  Dash --> Store["BudgetsStoreService (Signals, Grouped incomes/expenses & stale-response guards)"]
  Budgets --> Store
  Detail --> Store
  ShopList --> ShopStore["ShoppingListsStoreService (Signals, sequence guards & optimistic rollback)"]
  ShopDetail --> ShopStore
  ShopDetail --> ShopUtils["shopping-list.utils.ts (BigInt HALF_UP + grouping + search)"]
  Dash --> Palette["chart-palette.ts (LUMO_CHART_PALETTE 10 cores sem verde)"]
```
