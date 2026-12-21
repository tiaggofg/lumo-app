# Neon Scale-to-Zero & Database Pool Tuning Specification

**Status**: Approved
**Approved**: 2026-12-21 - user: "pode aprovar a spec"

## Problem Statement

O backend Quarkus em produção impede o banco PostgreSQL serverless (Neon) de entrar em *auto-suspend* (5 minutos de inatividade), esgotando a cota gratuita mensal de `100 CU-hrs` em ~17 dias (`400h × 0,25 CU`). Duas causas diretas no repositório mantêm o compute ligado 24/7: (1) o `healthcheck` dos containers consulta `/q/health/ready` a cada 15 segundos com `DataSourceHealthCheck` ativo por padrão, disparando 5.760 validações SQL por dia; e (2) o pool JDBC Agroal usa os defaults `idle-removal-interval=5M` e `background-validation-interval=2M`, mantendo conexões abertas e validando-as periodicamente no banco. Esta especificação define os ajustes de healthcheck, pool Agroal e documentação necessários para permitir hibernação efetiva do Neon sem regressões na inicialização, nos testes nem na experiência após *cold start*.

## Goals

- [x] Eliminar 100% das queries periódicas de healthcheck contra o PostgreSQL, mantendo o monitoramento de saúde do container Docker via `/q/health/live`.
- [x] Configurar o pool Agroal em `%prod` para fechar conexões ociosas em 1 minuto, desligar validação em background e tolerar o *cold start* do Neon (até 15s na aquisição de conexão).
- [x] Garantir validação automatizada (testes de integração e verificação dos arquivos Compose) e documentação operacional atualizada para bancos PostgreSQL serverless (Neon).

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
| --- | --- |
| Migração de provedor de banco de dados ou alteração de schema SQL/Liquibase | Problema é estritamente de retenção de conexões e healthcheck do runtime |
| Remoção da extensão `quarkus-smallrye-health` | `/q/health/live` e `/q/health/ready` permanecem úteis para liveness do container e monitoramento sem tocar o banco |
| Endpoint HTTP customizado de diagnóstico de banco sob demanda | Desnecessário; erros de conectividade real já são refletidos nas rotas `/api/v1/**` e no startup fail-fast do Liquibase/Hibernate |
| Alteração de comportamento do frontend Angular ou webhooks Pluggy | Nenhum polling periódico de frontend/backend foi identificado no repositório; escopo é exclusivamente backend/Compose/docs |
| Configuração automatizada do painel Neon via API/Terraform | Criação de conta, restauração de backup, auto-suspend de 5 min e escolha do endpoint `-pooler` são operados manualmente no console do Neon |

---

## Assumptions & Open Questions

Every ambiguity is resolved or recorded here - nothing is left silently unclear.

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Escopo de `quarkus.datasource.health.enabled=false` | Propriedade global em `application.properties` (não apenas `%prod.`) | Trata-se de propriedade *build-time* no Quarkus; defini-la globalmente garante omissão do bean `DataSourceHealthCheck` na imagem de produção, protege execuções locais contra Neon (`--no-deps`) e permite que o teste `@QuarkusTest` comprove a ausência do check de banco em `/q/health/ready` | y |
| Endpoint de `healthcheck` nos Compose (`prod` e local) | Trocar `/q/health/ready` por `/q/health/live` em `docker-compose.prod.amd64.yml`, `docker-compose.prod.arm64.yml` e `docker-compose.yml` mantendo `interval: 15s` nos de produção | `/q/health/live` valida a JVM/servidor HTTP em memória sem abrir conexão SQL; Liquibase e validação de schema Hibernate já executam fail-fast antes de o HTTP abrir a porta `8080` | y |
| Parâmetros do pool Agroal em `%prod` | `min-size=0`, `initial-size=0`, `background-validation-interval=0`, `idle-removal-interval=PT1M`, `max-lifetime=PT10M`, `acquisition-timeout=PT15S` | Zera o pool em 1 min (bem abaixo dos 5 min do auto-suspend do Neon), desliga pings periódicos em background, recicla conexões antigas e absorve o *cold start* de 1–3s do Neon sem timeout | y |
| Variáveis de ambiente customizadas para o pool | Não criar variáveis customizadas no Compose; confiar no override nativo do SmallRye Config (`QUARKUS_DATASOURCE_JDBC_*`) se necessário | Mantém os arquivos `docker-compose.prod.*.yml` enxutos sem perder flexibilidade operacional em Portainer CE | y |
| Dimensões implícitas (falha externa/timeout, observabilidade, ciclo de vida de conexões; demais dimensões) | Cobertas pelos critérios `NEON-05..NEON-08` e Edge Cases (timeout de cold start `PT15S`, fail-fast no boot do Liquibase, reciclagem `PT10M`); remaining dimensions N/A for this scope | Escopo restrito a configuração de pool JDBC, liveness HTTP e documentação; sem novas rotas de domínio, persistência ou autenticação | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Desacoplar Health Checks do Banco de Dados ⭐ MVP

**User Story**: As a maintainer running Lumo against a serverless PostgreSQL (Neon), I want container health probes and `/q/health/ready` to never query the database so that Docker healthchecks stop resetting Neon's 5-minute auto-suspend timer.

**Why P1**: O `healthcheck` do Docker a cada 15s em `/q/health/ready` é a causa primária do consumo de 100% da cota mensal (5.760 queries/dia mantendo o compute ligado 24/7).

**Acceptance Criteria**:

1. (`NEON-01`) The `backend/src/main/resources/application.properties` SHALL set `quarkus.datasource.health.enabled=false` so Quarkus omits the Agroal `DataSourceHealthCheck` bean at build time.
2. (`NEON-02`) WHEN an unauthenticated client sends `GET /q/health/ready` or `GET /q/health/live` THEN the backend SHALL return HTTP `200` with JSON `"status": "UP"` and zero entries named `"Database connections health check"` in `checks`.
3. (`NEON-03`) The `docker-compose.prod.amd64.yml` and `docker-compose.prod.arm64.yml` SHALL configure the `backend` healthcheck command as `curl -fsS http://localhost:8080/q/health/live || exit 1` while preserving `interval: 15s`, `timeout: 5s`, `retries: 10`, and `start_period: 30s`.
4. (`NEON-04`) The `docker-compose.yml` SHALL configure the `backend` healthcheck request path as `GET /q/health/live` so local runs connected to an external PostgreSQL (`--no-deps`) also avoid querying the database on health probes.

**Independent Test**: Executar `./mvnw verify` confirmando que `AuthProtectionIT` (ou teste dedicado de health) recebe `200 OK` em `/q/health/live` e `/q/health/ready` com `checks` sem `"Database connections health check"`, e validar `docker compose -f docker-compose.prod.amd64.yml config`, `docker compose -f docker-compose.prod.arm64.yml config` e `docker compose config`.

---

### P1: Tuning do Pool JDBC Agroal em `%prod` para Scale-to-Zero ⭐ MVP

**User Story**: As a maintainer running Lumo in production on Neon, I want Agroal to release idle connections quickly without background validation pings and wait cleanly during Neon cold starts so that the compute suspends during idle periods and wakes transparently on the next user request.

**Why P1**: Mesmo sem healthchecks no banco, os defaults do Agroal (`background-validation-interval=2M` e `idle-removal-interval=5M`) mantêm conexões vivas e impedem ou atrasam o *auto-suspend*, enquanto `acquisition-timeout=5S` é curto para *cold starts* do Neon.

**Acceptance Criteria**:

1. (`NEON-05`) The `backend/src/main/resources/application.properties` SHALL configure `%prod.quarkus.datasource.jdbc.min-size=0` and `%prod.quarkus.datasource.jdbc.initial-size=0` so the production pool holds zero pinned connections at rest.
2. (`NEON-06`) The `backend/src/main/resources/application.properties` SHALL configure `%prod.quarkus.datasource.jdbc.background-validation-interval=0` so Agroal executes zero periodic validation queries on idle connections.
3. (`NEON-07`) The `backend/src/main/resources/application.properties` SHALL configure `%prod.quarkus.datasource.jdbc.idle-removal-interval=PT1M` so idle connections are closed within 1 minute, below Neon's 5-minute auto-suspend window.
4. (`NEON-08`) The `backend/src/main/resources/application.properties` SHALL configure `%prod.quarkus.datasource.jdbc.acquisition-timeout=PT15S` and `%prod.quarkus.datasource.jdbc.max-lifetime=PT10M` so requests after a Neon auto-suspend tolerate cold-start wake-up latency and long-lived connections recycle cleanly.
5. (`NEON-09`) WHILE the `%dev` or `%test` profile is active, the backend SHALL preserve Dev Services PostgreSQL 17 and pass `./mvnw verify` without regression across unit, ArchUnit, and integration suites.

**Independent Test**: Executar teste automatizado validando as propriedades efetivas de `%prod` em `application.properties` e rodar `./mvnw verify` + build/execução real com request HTTP em `/q/health/live` e `/q/health/ready`.

---

### P2: Documentação Operacional para PostgreSQL Serverless (Neon)

**User Story**: As a maintainer configuring production on Portainer CE with Neon, I want `docs/deploy-e-ci-cd.md` and `README.md` to reflect `/q/health/live` and the Neon scale-to-zero settings so that future setups avoid exhausting compute hours.

**Why P2**: Mantém a documentação 100% sincronizada com o código e registra as boas práticas operacionais do Neon (auto-suspend, `-pooler`, clientes SQL externos).

**Acceptance Criteria**:

1. (`NEON-10`) The repository SHALL update `docs/deploy-e-ci-cd.md` (and `README.md` where healthcheck/deploy details appear) to document the `/q/health/live` container healthcheck, the `%prod` Agroal scale-to-zero properties (`min-size=0`, `background-validation-interval=0`, `idle-removal-interval=PT1M`, `acquisition-timeout=PT15S`, `max-lifetime=PT10M`, `health.enabled=false`), and operational Neon checklist items (auto-suspend 5 min, compute mínimo `0.25 CU`, uso opcional do endpoint `-pooler`, e não deixar clientes SQL/monitores externos conectados continuamente).

**Independent Test**: Revisar `docs/deploy-e-ci-cd.md` e `README.md` confirmando ausência de referências desatualizadas ao healthcheck `/q/health/ready` nos containers de produção e presença da seção de tuning para Neon.

---

## Edge Cases

- IF the Neon compute is suspended when an authenticated API request arrives THEN Agroal SHALL open a fresh connection waiting up to `PT15S` (`acquisition-timeout`) instead of failing at the default 5-second timeout.
- IF PostgreSQL is unreachable or credentials are invalid during container startup THEN Liquibase migration or Hibernate schema validation SHALL fail fast before Quarkus binds HTTP port `8080`, so `/q/health/live` never reports `200 OK` for a broken startup.
- IF an operator needs to adjust any `%prod` JDBC pool interval in Portainer CE without rebuilding the image THEN Quarkus SmallRye Config SHALL accept runtime overrides via `QUARKUS_DATASOURCE_JDBC_IDLE_REMOVAL_INTERVAL`, `QUARKUS_DATASOURCE_JDBC_ACQUISITION_TIMEOUT`, and `QUARKUS_DATASOURCE_JDBC_MAX_LIFETIME`.

---

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| NEON-01 | P1: Desacoplar Health Checks do Banco de Dados | Phase 1 (T1, T2) | In Tasks |
| NEON-02 | P1: Desacoplar Health Checks do Banco de Dados | Phase 1 (T3) | In Tasks |
| NEON-03 | P1: Desacoplar Health Checks do Banco de Dados | Phase 2 (T4, T5) | In Tasks |
| NEON-04 | P1: Desacoplar Health Checks do Banco de Dados | Phase 2 (T6) | In Tasks |
| NEON-05 | P1: Tuning do Pool JDBC Agroal em `%prod` para Scale-to-Zero | Phase 1 (T1, T2) | In Tasks |
| NEON-06 | P1: Tuning do Pool JDBC Agroal em `%prod` para Scale-to-Zero | Phase 1 (T1, T2) | In Tasks |
| NEON-07 | P1: Tuning do Pool JDBC Agroal em `%prod` para Scale-to-Zero | Phase 1 (T1, T2) | In Tasks |
| NEON-08 | P1: Tuning do Pool JDBC Agroal em `%prod` para Scale-to-Zero | Phase 1 (T1, T2) | In Tasks |
| NEON-09 | P1: Tuning do Pool JDBC Agroal em `%prod` para Scale-to-Zero | Phase 1 (T3) | In Tasks |
| NEON-10 | P2: Documentação Operacional para PostgreSQL Serverless (Neon) | Phase 3 (T7, T8) | In Tasks |

**Coverage:** 10 total, 10 mapped to tasks, 0 unmapped

---

## Sources

- Diagnóstico de consumo Neon (`100 CU-hrs` em ~400h a `0.25 CU`, 2026-12-17) - identificou `healthcheck` de 15s em `/q/health/ready` e defaults do Agroal (`background-validation-interval=2M`, `idle-removal-interval=5M`).
- `docker-compose.prod.amd64.yml`, `docker-compose.prod.arm64.yml`, `docker-compose.yml` - configuração atual dos healthchecks.
- `backend/src/main/resources/application.properties` e `backend/src/test/java/io/github/tiaggofg/lumo/infrastructure/auth/AuthProtectionIT.java` - configuração atual de datasource e cobertura de `/q/health/*`.
- `docs/deploy-e-ci-cd.md` e `.specs/STATE.md` (`AD-013`) - arquitetura de produção atual.

---

## Success Criteria

- [x] `GET /q/health/live` e `GET /q/health/ready` retornam `200 OK` sem executar nenhuma query no PostgreSQL (zero `Database connections health check` no payload).
- [x] Todos os arquivos Docker Compose (`prod.amd64`, `prod.arm64` e local) sondam `/q/health/live` e validam com `docker compose ... config`.
- [x] Pool Agroal em `%prod` configurado com `min-size=0`, `initial-size=0`, `background-validation-interval=0`, `idle-removal-interval=PT1M`, `max-lifetime=PT10M` e `acquisition-timeout=PT15S`.
- [x] Suíte completa de backend (`./mvnw verify`) e qualidade estática passam sem regressões, e `docs/deploy-e-ci-cd.md` reflete o tuning para Neon.
