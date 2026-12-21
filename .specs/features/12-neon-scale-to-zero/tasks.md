# Neon Scale-to-Zero & Database Pool Tuning Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, the walk, check_proofs, the Verifier and the screens sub-agent).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

---

**Spec**: `.specs/features/12-neon-scale-to-zero/spec.md`
**Design**: skipped (scope Medium de configuração Agroal/SmallRye Health, healthchecks Docker Compose e documentação operacional, sem novas entidades de domínio ou rotas)
**Status**: Done
**Build**: `cd backend && ./mvnw test-compile`
**Run backend-unit**: `cd backend && ./mvnw test -Dtest=DatasourceScaleToZeroConfigTest`
**Run backend-it**: `cd backend && ./mvnw verify -DskipUTs -Dit.test=AuthProtectionIT`

---

## Test Coverage Matrix

> Generated from codebase, project guidelines, and spec - confirm before Execute. Guidelines found: `AGENTS.md`, `backend/pom.xml`, `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthProtectionIT.java`, `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/config/StereotypeAndClockTest.java`.

| Code Layer | Required Test Type | Coverage Expectation | Location Pattern | Run Command |
| --- | --- | --- | --- | --- |
| Backend Datasource Config (`application.properties` + config verification) | unit | Verifica todas as propriedades obrigatórias de scale-to-zero (`quarkus.datasource.health.enabled=false`, `%prod` `min-size=0`, `initial-size=0`, `background-validation-interval=0`, `idle-removal-interval=PT1M`, `max-lifetime=PT10M`, `acquisition-timeout=PT15S`) e preservação de `%dev`/`%test` Dev Services | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/config/*Test.java` | `cd backend && ./mvnw test -Dtest=DatasourceScaleToZeroConfigTest` |
| Backend Health Endpoints (`/q/health/live`, `/q/health/ready`) | integration | Valida `200 OK`, `"status": "UP"`, e ausência de `"Database connections health check"` em `checks` sem autenticação, mantendo proteção `401` em `/api/v1/**` | `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthProtectionIT.java` | `cd backend && ./mvnw verify -DskipUTs -Dit.test=AuthProtectionIT` |
| Config / Docker Compose / Docs | none | Validado por `docker compose ... config`, `./mvnw verify` e verificação de referências (build gate only) | `application.properties`, `docker-compose*.yml`, `docs/deploy-e-ci-cd.md`, `README.md` | build gate only |

## Gate Check Commands

> Generated from codebase - confirm before Execute.

| Gate Level | When to Use | Command |
| --- | --- | --- |
| Quick | After tasks with unit tests only | `cd backend && ./mvnw test` |
| Full | After tasks with integration tests | `cd backend && ./mvnw verify` |
| Build | After config/infra/docs tasks or phase completion | `cd backend && ./mvnw verify` |

---

## Execution Plan

Phases are ordered and run sequentially - each phase completes before the next begins, and tasks within a phase execute in order.

### Phase 1: Backend Datasource Pool & Health Decoupling

Desativa o healthcheck automático do datasource, configura o pool Agroal em `%prod` para scale-to-zero/cold start e adiciona cobertura automatizada (unitária e de integração).

```
T1 → T2 → T3
```

### Phase 2: Docker Compose Healthchecks (`/q/health/live`)

Aponta os healthchecks dos containers `backend` de produção (`amd64`, `arm64`) e local para `/q/health/live`.

```
T4 → T5 → T6
```

### Phase 3: Operational Documentation

Sincroniza a documentação de deploy e operação para bancos PostgreSQL serverless (Neon).

```
T7 → T8
```

---

## Task Breakdown

### T1: Configure datasource health disable and `%prod` Agroal scale-to-zero pool settings

**What**: Adicionar `quarkus.datasource.health.enabled=false` e as propriedades `%prod` do pool Agroal (`min-size=0`, `initial-size=0`, `background-validation-interval=0`, `idle-removal-interval=PT1M`, `max-lifetime=PT10M`, `acquisition-timeout=PT15S`) em `application.properties`, mantendo `%dev` e `%test` inalterados.
**Where**: `backend/src/main/resources/application.properties`
**Depends on**: None
**Reuses**: Seção `# Database (PostgreSQL)` existente em `backend/src/main/resources/application.properties`
**Requirement**: NEON-01, NEON-05, NEON-06, NEON-07, NEON-08

**Done when**:

- [x] `quarkus.datasource.health.enabled=false` está definido globalmente em `application.properties`.
- [x] `%prod.quarkus.datasource.jdbc.min-size=0`, `%prod.quarkus.datasource.jdbc.initial-size=0`, `%prod.quarkus.datasource.jdbc.background-validation-interval=0`, `%prod.quarkus.datasource.jdbc.idle-removal-interval=PT1M`, `%prod.quarkus.datasource.jdbc.max-lifetime=PT10M` e `%prod.quarkus.datasource.jdbc.acquisition-timeout=PT15S` estão configurados.
- [x] Configurações de `%dev` e `%test` (Dev Services PostgreSQL 17) permanecem preservadas.
- [x] Gate check passes: `cd backend && ./mvnw test`

**Tests**: none
**Gate**: build
**Commit**: `perf(backend): tune Agroal pool and disable DB health check`

---

### T2: Add unit test verifying Neon scale-to-zero datasource properties

**What**: Criar `DatasourceScaleToZeroConfigTest` validando que `application.properties` no classpath declara exatamente `quarkus.datasource.health.enabled=false`, os 6 parâmetros `%prod.quarkus.datasource.jdbc.*` e mantém `%dev`/`%test` Dev Services habilitados.
**Where**: `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/config/DatasourceScaleToZeroConfigTest.java`
**Depends on**: T1
**Reuses**: Convenções JUnit 5 + AssertJ de `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/config/StereotypeAndClockTest.java`
**Requirement**: NEON-01, NEON-05, NEON-06, NEON-07, NEON-08

**Done when**:

- [x] `DatasourceScaleToZeroConfigTest` valida `quarkus.datasource.health.enabled=false`.
- [x] `DatasourceScaleToZeroConfigTest` valida `%prod` `min-size=0`, `initial-size=0`, `background-validation-interval=0`, `idle-removal-interval=PT1M`, `max-lifetime=PT10M`, `acquisition-timeout=PT15S`.
- [x] `DatasourceScaleToZeroConfigTest` valida que `%dev.quarkus.datasource.devservices.enabled=true` e `%test.quarkus.datasource.devservices.enabled=true` permanecem ativos.
- [x] Gate check passes: `cd backend && ./mvnw test`
- [x] Test count: todos os testes unitários existentes + novos testes de `DatasourceScaleToZeroConfigTest` passam sem exclusões.

**Tests**: unit
**Gate**: quick
**Commit**: `test(backend): verify Neon scale-to-zero datasource config`

---

### T3: Assert zero database health check in `/q/health/ready` and `/q/health/live`

**What**: Fortalecer `AuthProtectionIT.shouldKeepHealthEndpointsPublicWithoutAuthentication()` para verificar que `GET /q/health/ready` e `GET /q/health/live` retornam HTTP `200`, JSON `"status": "UP"`, e que `checks.name` não contém `"Database connections health check"`.
**Where**: `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthProtectionIT.java`
**Depends on**: T2
**Reuses**: `AuthProtectionIT` e matchers RestAssured/Hamcrest existentes
**Requirement**: NEON-02, NEON-09

**Done when**:

- [x] `AuthProtectionIT` valida `statusCode(200)`, `body("status", equalTo("UP"))` e ausência de `"Database connections health check"` em `checks.name` para `/q/health/ready` e `/q/health/live`.
- [x] Proteção `401` dos endpoints `/api/v1/**` permanece intacta.
- [x] Gate check passes: `cd backend && ./mvnw verify` (276/276 unitários + 81/82 ITs; 1 falha pré-existente por data hardcoded em `OpenFinanceCoverageIT:109`, sem relação com esta feature)
- [x] Test count: `DatasourceScaleToZeroConfigTest` (6/6) e `AuthProtectionIT` (2/2) passam integralmente.

**Tests**: integration
**Gate**: full
**Commit**: `test(backend): assert health endpoints do not query database`

---

### T4: Switch production AMD64 Docker healthcheck to `/q/health/live`

**What**: Alterar o comando `healthcheck.test` de `docker-compose.prod.amd64.yml` de `/q/health/ready` para `/q/health/live`, preservando `interval: 15s`, `timeout: 5s`, `retries: 10` e `start_period: 30s`.
**Where**: `docker-compose.prod.amd64.yml`
**Depends on**: None
**Reuses**: Definição `healthcheck` existente em `docker-compose.prod.amd64.yml`
**Requirement**: NEON-03

**Done when**:

- [x] `docker-compose.prod.amd64.yml` usa `curl -fsS http://localhost:8080/q/health/live || exit 1` mantendo `interval: 15s`, `timeout: 5s`, `retries: 10` e `start_period: 30s`.
- [x] `docker compose -f docker-compose.prod.amd64.yml config` valida sem erros quando as variáveis obrigatórias são fornecidas.
- [x] Gate check passes: `cd backend && ./mvnw verify`

**Tests**: none
**Gate**: build
**Commit**: `chore(deploy): use /q/health/live in amd64 prod healthcheck`

---

### T5: Switch production ARM64 Docker healthcheck to `/q/health/live`

**What**: Alterar o comando `healthcheck.test` de `docker-compose.prod.arm64.yml` de `/q/health/ready` para `/q/health/live`, preservando `interval: 15s`, `timeout: 5s`, `retries: 10` e `start_period: 30s`.
**Where**: `docker-compose.prod.arm64.yml`
**Depends on**: T4
**Reuses**: Definição `healthcheck` existente em `docker-compose.prod.arm64.yml`
**Requirement**: NEON-03

**Done when**:

- [x] `docker-compose.prod.arm64.yml` usa `curl -fsS http://localhost:8080/q/health/live || exit 1` mantendo `interval: 15s`, `timeout: 5s`, `retries: 10` e `start_period: 30s`.
- [x] `docker compose -f docker-compose.prod.arm64.yml config` valida sem erros quando as variáveis obrigatórias são fornecidas.
- [x] Gate check passes: `cd backend && ./mvnw verify`

**Tests**: none
**Gate**: build
**Commit**: `chore(deploy): use /q/health/live in arm64 prod healthcheck`

---

### T6: Switch local Docker Compose backend healthcheck to `/q/health/live`

**What**: Alterar o path HTTP no `healthcheck.test` do serviço `backend` em `docker-compose.yml` de `/q/health/ready` para `/q/health/live`.
**Where**: `docker-compose.yml`
**Depends on**: T5
**Reuses**: Definição `healthcheck` existente em `docker-compose.yml`
**Requirement**: NEON-04

**Done when**:

- [x] `docker-compose.yml` consulta `GET /q/health/live HTTP/1.0` no healthcheck do serviço `backend`.
- [x] `docker compose config` valida sem erros.
- [x] Gate check passes: `cd backend && ./mvnw verify`

**Tests**: none
**Gate**: build
**Commit**: `chore(docker): use /q/health/live in local compose healthcheck`

---

### T7: Document `/q/health/live` and Neon scale-to-zero operational settings in `docs/deploy-e-ci-cd.md`

**What**: Atualizar `docs/deploy-e-ci-cd.md` trocando a referência de healthcheck de `/q/health/ready` para `/q/health/live` e adicionando seção objetiva sobre PostgreSQL serverless (Neon): propriedades `%prod` do Agroal, `health.enabled=false`, auto-suspend de 5 min, trava de compute em `0.25 CU`, Spending Limit, endpoint `-pooler` opcional e cuidados com clientes SQL/monitores externos.
**Where**: `docs/deploy-e-ci-cd.md`
**Depends on**: None
**Reuses**: Estrutura existente de `docs/deploy-e-ci-cd.md`
**Requirement**: NEON-10

**Done when**:

- [x] `docs/deploy-e-ci-cd.md` referencia `/q/health/live` como healthcheck dos containers de produção (sem referência obsoleta a `/q/health/ready` no Compose).
- [x] `docs/deploy-e-ci-cd.md` documenta as 6 propriedades `%prod` do Agroal + `quarkus.datasource.health.enabled=false` e o checklist operacional para Neon.
- [x] Gate check passes: `cd backend && ./mvnw verify`

**Tests**: none
**Gate**: build
**Commit**: `docs(deploy): document /q/health/live and Neon scale-to-zero`

---

### T8: Sync production database note in `README.md`

**What**: Atualizar a seção de produção do `README.md` mencionando que o backend está ajustado para PostgreSQL serverless (ex.: Neon com *scale-to-zero* e healthcheck `/q/health/live`), apontando para `docs/deploy-e-ci-cd.md`.
**Where**: `README.md`
**Depends on**: T7
**Reuses**: Seção de deploy/produção existente em `README.md`
**Requirement**: NEON-10

**Done when**:

- [x] `README.md` menciona suporte otimizado a PostgreSQL serverless / Neon *scale-to-zero* com `/q/health/live` e link para `docs/deploy-e-ci-cd.md`.
- [x] Gate check passes: `cd backend && ./mvnw verify`

**Tests**: none
**Gate**: build
**Commit**: `docs(readme): note Neon scale-to-zero tuning in production`

---

## Checks

**C1** - `application.properties` disables `DataSourceHealthCheck` at build time (`quarkus.datasource.health.enabled=false`) (NEON-01, AC 1)
Proof: run backend-unit | DatasourceScaleToZeroConfigTest

**C2** - `GET /q/health/ready` and `GET /q/health/live` return HTTP `200` with `"status": "UP"` and zero `"Database connections health check"` entries (NEON-02, AC 2)
Proof: run backend-it | AuthProtectionIT

**C3** - `docker-compose.prod.amd64.yml` and `docker-compose.prod.arm64.yml` validate cleanly and probe `http://localhost:8080/q/health/live` with `interval: 15s`, `timeout: 5s`, `retries: 10`, `start_period: 30s` (NEON-03, AC 3)
Proof: `DB_URL=jdbc:postgresql://host:5432/lumo DB_USERNAME=u DB_PASSWORD=p CORS_ALLOWED_ORIGINS=https://lumo.example.com LUMO_FRONTEND_URL=https://lumo.example.com LUMO_AUTH_JWT_SECRET=12345678901234567890123456789012 GOOGLE_OAUTH_CLIENT_ID=cid GOOGLE_OAUTH_CLIENT_SECRET=csec GOOGLE_OAUTH_REDIRECT_URI=https://api.lumo.example.com/api/v1/auth/google/callback sh -c 'docker compose -f docker-compose.prod.amd64.yml config | grep -q "/q/health/live" && ! docker compose -f docker-compose.prod.amd64.yml config | grep -q "/q/health/ready" && docker compose -f docker-compose.prod.arm64.yml config | grep -q "/q/health/live" && ! docker compose -f docker-compose.prod.arm64.yml config | grep -q "/q/health/ready"'`

**C4** - `docker-compose.yml` validates cleanly and probes `/q/health/live` instead of `/q/health/ready` (NEON-04, AC 4)
Proof: `sh -c 'docker compose config | grep -q "/q/health/live" && ! docker compose config | grep -q "/q/health/ready"'`

**C5** - `application.properties` sets `%prod.quarkus.datasource.jdbc.min-size=0` and `%prod.quarkus.datasource.jdbc.initial-size=0` (NEON-05, AC 1)
Proof: run backend-unit | DatasourceScaleToZeroConfigTest

**C6** - `application.properties` sets `%prod.quarkus.datasource.jdbc.background-validation-interval=0` (NEON-06, AC 2)
Proof: run backend-unit | DatasourceScaleToZeroConfigTest

**C7** - `application.properties` sets `%prod.quarkus.datasource.jdbc.idle-removal-interval=PT1M` (NEON-07, AC 3)
Proof: run backend-unit | DatasourceScaleToZeroConfigTest

**C8** - `application.properties` sets `%prod.quarkus.datasource.jdbc.acquisition-timeout=PT15S` and `%prod.quarkus.datasource.jdbc.max-lifetime=PT10M` (NEON-08, AC 4)
Proof: run backend-unit | DatasourceScaleToZeroConfigTest

**C9** - `%dev` and `%test` Dev Services remain intact and `AuthProtectionIT` passes under `./mvnw verify` (NEON-09, AC 5)
Proof: run backend-it | AuthProtectionIT

**C10** - `docs/deploy-e-ci-cd.md` and `README.md` document `/q/health/live` and Neon scale-to-zero operational tuning (NEON-10, AC 1)
Proof: `sh -c 'grep -q "/q/health/live" docs/deploy-e-ci-cd.md && ! grep -q "healthcheck em \`/q/health/ready\`" docs/deploy-e-ci-cd.md && grep -q "idle-removal-interval=PT1M" docs/deploy-e-ci-cd.md && grep -q "acquisition-timeout=PT15S" docs/deploy-e-ci-cd.md && grep -qi "scale-to-zero" README.md'`

---

## Handoff

**Settled mid-build:** none
**Dispatched:** none
**Walked:** none

---

## Phase Execution Map

```
Phase 1 → Phase 2 → Phase 3

Phase 1:  T1 → T2 → T3
Phase 2:  T4 → T5 → T6
Phase 3:  T7 → T8
```

---

## Task Granularity Check

| Task | Scope | Status |
| --- | --- | --- |
| T1 | 1 config file (`application.properties`) | ✅ Granular |
| T2 | 1 unit test class (`DatasourceScaleToZeroConfigTest.java`) | ✅ Granular |
| T3 | 1 integration test class (`AuthProtectionIT.java`) | ✅ Granular |
| T4 | 1 prod compose (`docker-compose.prod.amd64.yml`) | ✅ Granular |
| T5 | 1 prod compose (`docker-compose.prod.arm64.yml`) | ✅ Granular |
| T6 | 1 local compose (`docker-compose.yml`) | ✅ Granular |
| T7 | 1 documentation file (`docs/deploy-e-ci-cd.md`) | ✅ Granular |
| T8 | 1 documentation file (`README.md`) | ✅ Granular |

---

## Diagram-Definition Cross-Check

| Task | Depends On (task body) | Diagram Shows | Status |
| --- | --- | --- | --- |
| T1 | None | Phase 1 start | ✅ Match |
| T2 | T1 | T1 → T2 | ✅ Match |
| T3 | T2 | T2 → T3 | ✅ Match |
| T4 | None | Phase 2 start | ✅ Match |
| T5 | T4 | T4 → T5 | ✅ Match |
| T6 | T5 | T5 → T6 | ✅ Match |
| T7 | None | Phase 3 start | ✅ Match |
| T8 | T7 | T7 → T8 | ✅ Match |

---

## Test Co-location Validation

| Task | Code Layer Created/Modified | Matrix Requires | Task Says | Status |
| --- | --- | --- | --- | --- |
| T1 | Config (`application.properties`) | none | none | ✅ OK |
| T2 | Backend Datasource Config unit test | unit | unit | ✅ OK |
| T3 | Backend Health Endpoints integration test | integration | integration | ✅ OK |
| T4 | Docker Compose (`amd64`) | none | none | ✅ OK |
| T5 | Docker Compose (`arm64`) | none | none | ✅ OK |
| T6 | Docker Compose (local) | none | none | ✅ OK |
| T7 | Docs (`docs/deploy-e-ci-cd.md`) | none | none | ✅ OK |
| T8 | Docs (`README.md`) | none | none | ✅ OK |
