# AGENTS.md — RoastFlow Project Engineering Rules

## 1. Project Mission

RoastFlow is a Java backend portfolio project that must also support real coffee-business operations. Its target workflow covers:

1. Procurement
2. Processing
3. Green Bean management
4. Inventory
5. Sorting
6. Roasting

Correct business data, traceability, inventory integrity, and recoverability take priority over implementation speed or adding endpoints.

## 2. Verified Technical Baseline

The last documented audit reported this baseline. Re-check the repository before relying on it because the code may have changed since the audit:

- Java 21
- Spring Boot 4.1.1
- Maven Wrapper; use `./mvnw`
- PostgreSQL 18
- Flyway migrations V1–V8 at the time of the audit
- Spring Data JPA / Hibernate
- UUID identifiers
- `spring.jpa.hibernate.ddl-auto=validate`
- `spring.jpa.open-in-view=false`
- Modular monolith rooted at `com.flx.porto.roastflow`
- Modules: `procurement`, `processing`, `greenbean`, `inventory`, `roasting`, plus shared `common/exception`
- Existing architecture decisions are documented in ADR files. Read relevant ADRs and `DOMAIN.md` before changing domain behavior.

The previous audit recorded `./mvnw clean test` with 157/157 tests passing before commit `9da372f`. Treat this only as a historical baseline, not proof that the current branch passes.

## 3. Architecture Rules

- Preserve the modular-monolith architecture. Do not introduce microservices unless explicitly requested and justified.
- Keep module-first, layer-second package organization.
- Follow the existing layering: Controller → Service interface → Service implementation → Repository.
- Keep entities inside the domain/persistence layer. Never expose JPA entities directly from REST endpoints.
- Follow the existing DTO conventions (records where consistent with neighboring code).
- Prefer rich domain models: state changes must go through meaningful domain methods, not public setters added for convenience.
- Keep business rules in the domain/service layer, not in controllers.
- Cross-module interactions must use clear service-level contracts. Do not casually reach into another module's repositories or mutate its entities directly.
- Before adding a new abstraction, inspect existing patterns and ADRs. Prefer consistency unless there is a documented reason to change it.
- Sorting must have a clear domain boundary. Decide whether it belongs inside `greenbean` or a separate module based on the existing domain model; do not create a module solely for naming symmetry.

## 4. Domain and Business Integrity

- Preserve the actual coffee workflow and terminology documented in `DOMAIN.md` and project documentation.
- Support both cherry purchases that enter processing and direct green-bean purchases that enter green-bean inventory.
- Processing methods include Natural, Honey, Washed, and Experimental Anaerobic Natural. Their lifecycle steps differ; do not force every method through an identical state sequence.
- Keep actual measured weights and dates. Do not silently substitute estimates or `LocalDate.now()` when the operator should provide the real event date.
- Record relevant input, output, loss, grade, defect, and waste quantities so mass balance can be reviewed.
- Do not assume fixed processing yields or fixed roasting shrinkage. Store actual measurements; estimates may be presented separately and explicitly labeled.
- Maintain traceability from purchase/source through cherry lot, processing batch, green-bean lot, sorting result, and roasting batch.
- Prevent invalid state transitions, over-allocation, negative stock, duplicate stock movements, and consumption beyond available stock.
- Any stock-changing business action must create the corresponding inventory ledger transaction in the same database transaction.
- Inventory history must be auditable. Do not silently edit or delete historical ledger entries to correct balances; use an explicit adjustment/correction workflow with a reason.
- Use exact decimal arithmetic (`BigDecimal`) for weights and money. Define and test scale and rounding rules explicitly.
- Validate aggregate-level limits under concurrency, not only per-request limits.
- Treat duplicate requests and concurrent operations as separate correctness concerns. Use database constraints/locking/transactions as appropriate; application pre-checks alone are insufficient for race-sensitive invariants.

## 5. Database and Migration Safety

- Flyway is the schema-change mechanism. Never modify a migration that may already have been applied; add a new migration instead.
- Never run destructive SQL, `deleteAll()`, reset, truncate, drop, or database cleanup against a development/production database unless the user explicitly approves the exact operation and target.
- Integration tests must use an isolated PostgreSQL Testcontainer or another explicitly isolated test database.
- Test configuration must fail safely if the container/test database is unavailable. It must never fall back to the developer's local `roastflow` database.
- Pin the PostgreSQL container image to the project's intended major version (currently documented as PostgreSQL 18); do not use `latest`.
- Keep application schema validation enabled. Do not switch to `ddl-auto=create`, `create-drop`, or `update` to make tests pass.
- Review migration SQL, constraints, indexes, defaults, and rollback/data compatibility implications before applying it.
- For migrations that may reject existing data or change persisted enum values, inspect existing data and explain the impact before implementation.
- Do not change credentials or database targets without explaining which environment is affected.

## 6. Testing Rules

- Add or update tests for every behavior change.
- Use unit tests for domain/service rules and PostgreSQL-backed integration tests for persistence, constraints, transaction behavior, and locking.
- Do not replace PostgreSQL integration tests with H2 when behavior depends on PostgreSQL semantics.
- Test both success and failure paths, including boundary values and invalid state transitions.
- For stock and aggregate invariants, include concurrency tests when simultaneous requests could violate the rule.
- For lifecycle features, test the full valid sequence and invalid/out-of-order transitions.
- Keep Mockito strict stubbing and follow the existing JUnit 5 / AssertJ / MockMvc conventions.
- Do not delete, weaken, skip, or broadly mock existing tests merely to get a green build.
- Run the narrowest relevant test first, then the broader suite. Before finishing a task, run at least `./mvnw verify` when the environment supports it; otherwise state exactly what could not be run and why.
- Report test counts and results accurately. Never claim tests passed if they were not executed.

## 7. REST API Conventions

- Follow the existing `/api/v1/<kebab-case-plural>` resource convention.
- Use explicit lifecycle action endpoints where that matches the established API pattern, e.g. `POST /{id}/<action>`.
- Use request DTO validation at the API boundary and enforce domain invariants again in the domain/service layer where necessary.
- Return consistent error responses through the existing global exception handling conventions.
- Do not expose stack traces, SQL messages, secrets, or internal implementation details in API errors.
- Keep response semantics and status codes consistent with neighboring endpoints and documented ADRs.
- Consider pagination for growing collection endpoints; do not introduce breaking API changes without documenting them.

## 8. Security and Operational Safety

- Treat the current unauthenticated API as local-development-only. Do not expose it to a public or shared network.
- Before operational deployment, implement authentication and deny-by-default authorization appropriate to actual user roles and business actions.
- Protect supplier contact details and other business-sensitive data from unauthorized access.
- Do not hardcode passwords, JWT secrets, API keys, or production credentials. Use environment-specific configuration or a secrets manager.
- Review actuator exposure, CORS, CSRF, rate limiting, and resource ownership when designing the security model. Do not apply cookie/session assumptions blindly to a stateless token API.
- Require a tested database backup and restore procedure before relying on RoastFlow for real business records.
- Keep development, test, and production configuration clearly separated.

## 9. Claude Code / Agent Workflow

For each task, work incrementally:

1. Inspect the relevant code, tests, `DOMAIN.md`, and ADRs.
2. Summarize the current behavior and identify impacted modules/files.
3. State assumptions, business rules, risks, and migration impact.
4. Propose a small implementation plan before editing.
5. Implement one cohesive use case at a time.
6. Add/update tests alongside the implementation.
7. Run relevant tests and then the broader verification suite.
8. Review the final diff for unrelated changes, accidental deletions, secrets, and regressions.
9. Report changed files, behavior, migration, tests actually run, results, and remaining risks.

Additional constraints:

- Do not make broad refactors while implementing a focused feature.
- Do not invent business requirements. If a rule is unclear and materially affects stored data, stock, money, or lifecycle, ask one concise clarification before coding.
- Do not silently change public API contracts, persisted enum values, migration history, or domain terminology.
- Do not mark a task complete while relevant tests are failing or unrun without clearly stating the limitation.
- Do not claim production readiness based only on a passing test suite.
- Prefer a short, reviewable diff over a large speculative implementation.

## 10. Definition of Done

A task is complete only when all applicable conditions are met:

- Business behavior matches the documented requirement.
- Domain invariants and transaction boundaries are correct.
- Database changes use a safe Flyway migration where needed.
- Request validation and API error behavior are covered.
- Relevant unit and integration tests pass.
- No test can accidentally target the development/production database.
- No unrelated files or existing behavior were changed unintentionally.
- Documentation/ADR updates are made when architecture or business rules change.
- The final report states exactly what changed, what was tested, and what remains.

## 11. Development Roadmap Order

Follow this sequence unless repository evidence or an explicitly approved decision changes it:

1. Foundation and safety: agent instructions, test database isolation, shared pinned PostgreSQL Testcontainers setup, configuration/validation fixes, date handling, and enum/domain consistency.
2. Procurement and inventory integrity: purchase allocation limits, complete inventory IN/OUT ledger, decimal rounding, database uniqueness, and concurrency tests.
3. Processing lifecycle: Natural, Honey, Washed, and Experimental Anaerobic Natural, with actual activity dates and weights.
4. Green Bean and Sorting: hulling, resting, lot traceability, grade/defect outputs, and inventory movements.
5. Roasting: green-bean consumption, roast batch/profile observations, actual output, roast loss, and roasted-bean inventory.
6. End-to-end workflow and reconciliation tests from purchase through roasting.
7. Security and production readiness before any operational deployment: authentication, authorization, secrets, backup/restore, HTTPS, deployment, and monitoring.
8. Portfolio readiness: CI, coverage reporting, dependency scanning, OpenAPI, README, ERD, architecture/workflow diagrams, and reproducible local setup.

Do not implement all phases at once. Work one approved task at a time.
