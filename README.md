# RoastFlow

[![CI](https://github.com/baihaqilp/roastflow/actions/workflows/ci.yml/badge.svg)](https://github.com/baihaqilp/roastflow/actions/workflows/ci.yml)

A backend for a real coffee processing and roasting business: buying cherry or green bean, processing it, resting and sorting the green bean, and roasting it. It is used for the business's own records and is written as a production-style Java portfolio project.

The priority is **correct stock and traceability**, not endpoint count: every stock movement is a ledger entry written in the same transaction, aggregate limits hold under concurrency, and every rule has a test that fails without it.

## Business flow

```mermaid
flowchart LR
    P[Purchase<br/>cherry or green bean] --> CL[Cherry lot]
    CL --> PB[Processing batch<br/>natural · honey · washed · anaerobic]
    PB -->|steps per method,<br/>drying, hulling| GB[Green bean lot]
    P -->|direct purchase| GB
    GB -->|rest ≥ 14 days| S[Sorting]
    S --> G[GOOD lot]
    S --> D[DEFECT lot<br/>given away / sold]
    G --> RB[Roasting batch] --> RC[Roasted coffee lot]
```

Each arrow that moves weight writes an `IN` or `OUT_*` row to the inventory ledger. Lots can be traced back from a roast to its farm and supplier, and forward from a purchase or farm to every roast.

## Highlights

| Concern | How it is handled |
| --- | --- |
| Stock integrity | Ledger entry for every movement in the caller's transaction (`Propagation.MANDATORY`); history is never edited, corrections are `ADJUSTMENT_IN/OUT` with a reason ([ADR-004](docs/DECISIONS.md), [ADR-020](docs/DECISIONS.md)) |
| Concurrency | Pessimistic row locks with a 3 s timeout on the parent of each aggregate limit (purchase allocation, lot consumption); proven by two-thread tests that fail without the lock ([ADR-007](docs/DECISIONS.md)) |
| Domain rules | Rich entities: processing steps per method in a fixed order, resting before sorting, roasting only from sorted GOOD lots, measured weights only (no assumed yields) |
| Money and weights | `BigDecimal` everywhere; `NUMERIC(15,3)` kg, `HALF_UP` to 2 decimals for amounts, request precision matched to columns ([ADR-013](docs/DECISIONS.md)) |
| Lot codes | Generated from an owner-editable format (`CH-{YYYY}-{SEQ:4}`) when left empty; the yearly number comes from one atomic upsert inside the creating transaction, so concurrent creates never share a number and a failed create gives it back ([ADR-030](docs/DECISIONS.md)) |
| Cost of goods | Cost per kg follows the traceability graph and the weight actually left after each loss, from purchase price to pouch, plus per-batch costs; receipts, products and purchases show profit from today's data ([ADR-033](docs/DECISIONS.md)) |
| Reconciliation | `GET /api/v1/inventory/reconciliation` compares ledger balance with lot stock per lot ([ADR-018](docs/DECISIONS.md)) |
| Traceability | Backward trace from a roasting batch or green bean lot to its batch, steps, cherry lot and purchase; forward tree from a purchase or farm to every roast and disposition, loaded with a fixed number of queries ([ADR-019](docs/DECISIONS.md), [ADR-028](docs/DECISIONS.md)) |
| Security | JWT access tokens (15 min) + single-use refresh tokens stored as hashes with replay detection, delivered to browsers only as an HttpOnly SameSite=Strict cookie checked with `Sec-Fetch-Site`; no CORS (frontend and API share one origin); BCrypt, deny-by-default roles, login and password-change throttling sharing one budget per user + address ([ADR-021](docs/DECISIONS.md), [ADR-029](docs/DECISIONS.md), [ADR-032](docs/DECISIONS.md)) |
| Audit | `created_by` on every business row and ledger entry via JPA auditing, plus the actor of each batch transition ([ADR-022](docs/DECISIONS.md)) |
| Operations | Tested backup/verify/restore scripts, encrypted offsite copies verified by decrypting them back, a health/backup-age check that alerts on Telegram only when the state changes, Docker Compose behind Caddy HTTPS ([docs/OPERATIONS.md](docs/OPERATIONS.md), [ADR-027](docs/DECISIONS.md)) |

## Architecture

A modular monolith. Modules talk through service contracts, never through each other's repositories ([ADR-012](docs/DECISIONS.md)).

```mermaid
flowchart TB
    subgraph app[Spring Boot application]
        procurement --> inventory
        processing --> procurement
        processing --> greenbean
        processing --> inventory
        greenbean --> procurement
        greenbean --> processing
        greenbean --> inventory
        roasting --> greenbean
        roasting --> inventory
        procurement & processing & greenbean & roasting --> codeformat
        costing --> procurement & processing & greenbean & roasting & sales
        sales --> greenbean
        sales --> roasting
        traceability --> procurement
        traceability --> processing
        traceability --> greenbean
        traceability --> roasting
        security
    end
    app --> db[(PostgreSQL 18<br/>Flyway V1–V23)]
```

All modules also use `common` (error handling). `traceability` owns no tables: it only reads through the other modules' service contracts. `processing` and `greenbean` reference each other on purpose: completing a batch creates its green bean lot through `GreenBeanLotService`, and the lot keeps a JPA reference back to its batch for traceability; replacing that reference with a plain id is deferred until it is needed (ADR-012).

Each module is `controller → service interface → service impl → repository`, with entities in `model/`, DTOs as records in `model/dto/`, and enums in `common/`.

## Tech stack

Java 21 · Spring Boot 4.1 (Spring Framework 7, Spring Security 7, Hibernate 7) · PostgreSQL 18 · Flyway · Maven · springdoc-openapi · JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers, JaCoCo · React 19, TypeScript, Vite, Mantine, Vitest · Docker Compose, Caddy · GitHub Actions

## Testing

546 backend tests, 75 frontend unit and component tests, and 2 end-to-end browser tests run on every push ([CI](.github/workflows/ci.yml)):

- **Domain** tests on real entities; **service unit** tests with strict Mockito stubs.
- **Controller** slice tests (`@WebMvcTest`) for mapping and validation.
- **Integration** tests on PostgreSQL 18 via Testcontainers: constraints, rollbacks, concurrency, lock timeouts, security with real tokens, an end-to-end purchase-to-roast flow that checks the ledger against stock, and a backup round-trip through the real verify script.
- Tests can never reach a developer database: the test configuration blanks the datasource, so a test without the Testcontainers import fails instead.
- New rules are **mutation-checked** — the rule is removed, the test must fail, then the rule is restored. Results are logged in [docs/PROGRESS.md](docs/PROGRESS.md).
- JaCoCo coverage: 95% of lines and 86% of branches. The build fails below 90% / 80%, so coverage cannot drop silently.

Dependabot proposes Maven and GitHub Actions updates weekly; each PR runs the same CI.

```bash
./mvnw verify   # needs Docker; coverage report in target/site/jacoco/index.html
```

## Frontend

A React + TypeScript web app in [`frontend/`](frontend/) (Vite, Mantine, TanStack Query), mobile-first so operators can use it on a phone. It is served by Caddy from the same origin as the API, so the API grants no CORS at all; the access token stays in memory and the refresh token is an HttpOnly cookie ([ADR-029](docs/DECISIONS.md)). API types are generated from the backend's OpenAPI spec and CI fails if they drift. Colors were chosen by measured WCAG AA contrast ([frontend/DESIGN.md](frontend/DESIGN.md)), and an end-to-end test drives the whole purchase-to-roast flow in Chrome at phone size against the real stack, with axe accessibility checks on every screen it passes.

Screens so far: login and password change; the processing operator's batches, with a batch page that offers only the next valid lifecycle action for its method; the roasting operator's flow — rested GOOD lots, recording a roast, reweighing roasted coffee and seeing where a roast came from; and the owner's procurement (master data, purchases and their allocation to lots) and green bean screens (sorting with the unaccounted rest previewed, DEFECT disposition, reweighing), stock reconciliation, the forward traceability tree and user management.

```bash
cd frontend && npm ci && npm run dev   # http://localhost:5173, proxies /api to the backend on :8080
npm test && npm run typecheck          # unit and component tests, strict TypeScript
./scripts/e2e.sh                       # (repo root) Playwright on a throwaway compose stack, with axe checks
```

## Running locally

```bash
export ROASTFLOW_JWT_SECRET="$(openssl rand -base64 48)"
export ROASTFLOW_OWNER_USERNAME=owner ROASTFLOW_OWNER_PASSWORD='choose-12+-chars'
export DB_PASSWORD=postgres   # PostgreSQL 18 on localhost:5432, database "roastflow"
./mvnw spring-boot:run
```

Or the full HTTPS stack:

```bash
cp .env.example .env   # fill in the secrets
docker compose up -d --build   # https://localhost:8443 serves the web app and the API
```

Then log in and call the API with the token:

```bash
curl -sk https://localhost:8443/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"owner","password":"..."}'
curl -sk https://localhost:8443/api/v1/purchases -H "Authorization: Bearer <accessToken>"
```

## API overview

Interactive docs (Swagger UI) are generated from the controllers and validation annotations. They are off by default and meant for development: run with `ROASTFLOW_API_DOCS_ENABLED=true` and open `http://localhost:8080/swagger-ui.html` (spec at `/v3/api-docs`), then log in and paste the access token into *Authorize* ([ADR-025](docs/DECISIONS.md)).

| Area | Endpoints (`/api/v1`) |
| --- | --- |
| Auth | `POST /auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/change-password` |
| Users (owner) | `POST/GET /users`, `POST /users/{id}/disable · enable · reset-password` |
| Procurement | `/suppliers`, `/farms`, `/coffee-varieties` (with `?q=` name search), `/purchases`, `/cherry-lots` (`?status=`) |
| Processing | `/processing-batches`, `/{id}/start · steps · start-drying · complete · cancel` |
| Green bean | `/green-bean-lots`, `/{id}/sortings · dispositions · weighings · traceability` |
| Roasting | `/roasting-batches`, `/{id}/traceability`, `/roasted-coffee-lots/{id}/weighings` |
| Inventory | `GET /inventory/reconciliation` |
| Sales (owner) | `POST/GET /products`, `PUT /products/{id}`, `GET /bulk-prices`, `PUT · DELETE /bulk-prices/{lotType}/{lotId}` |
| Sales (owner, cashier) | `POST/GET /sales`, `/sales/sellable`, `/sales/{id}`, `POST /sales/orders`, `POST /sales/{id}/pay · complete`; owner only: `/sales/summary`, `POST /sales/{id}/cancel` |
| Costing (owner) | `POST/GET /costing/entries`, `DELETE /costing/entries/{id}`, `GET /costing/sales/{id}`, `GET /costing/products?from=&to=`, `GET /costing/purchases`, `GET /costing/purchases/{id}` |
| Packaging (owner, roasting operator) | `POST/GET /packaging-runs`, `/packaging-runs/products`, `/packaging-runs/{id}` |
| Code formats (owner) | `GET /code-formats`, `PUT /code-formats/{type}`, `POST /code-formats/{type}/preview` |
| Traceability (owner) | `GET /traceability/purchases/{id}`, `/traceability/farms/{id}` |

Top-level lists are paginated (`?page=0&size=20`, size up to 100) and return `{content, page, size, totalElements, totalPages}` in a fixed order per resource ([ADR-026](docs/DECISIONS.md)).

Errors share one JSON shape (`timestamp, status, error, message, path`): 400 validation, 401/403 security, 404, 409 conflicts and lock timeouts, 422 business rules, 429 login throttling.

## Documentation

- [docs/DOMAIN.md](docs/DOMAIN.md) — business rules and vocabulary (in Indonesian, the owner's language)
- [docs/DECISIONS.md](docs/DECISIONS.md) — 29 architecture decision records
- [docs/DATABASE.md](docs/DATABASE.md) — ERD, migration history and schema
- [docs/OPERATIONS.md](docs/OPERATIONS.md) — running, backup, restore, HTTPS
- [docs/PROGRESS.md](docs/PROGRESS.md) — roadmap and verified test results per task
