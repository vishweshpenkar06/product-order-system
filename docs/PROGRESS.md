# Progress — ShopCore build

Built phase by phase per `docs/06_IMPLEMENTATION_PLAN.md`, one conventional
commit per phase on `main`, pushed to GitHub after every phase.

| Phase | Commit | Status |
|---|---|---|
| 0 Setup | `chore: bootstrap spring boot project with postgres compose` | ✅ |
| 1 DB & entities | `feat(db): add schema migration, entities and repositories` | ✅ |
| 2 Errors/DTO base | `feat(error): custom exceptions and global exception handler` | ✅ |
| 3 Security & auth | `feat(auth): jwt authentication, role hierarchy and seeded super admin` | ✅ |
| 4 Catalog | `feat(catalog): categories, products and inventory management` (+ N-3 low-stock) | ✅ |
| 5 Addresses | `feat(address): user address management` | ✅ |
| 6 Cart & validation | `feat(cart): cart management and mandatory validation service` | ✅ |
| 7 Checkout & orders | `feat(order): transactional checkout with inventory locking` (+ N-1 cancel) | ✅ |
| 8 Super-admin users | `feat(admin): super admin user and role management` | ✅ |
| 9 Tests | `test: unit and integration test suites incl. concurrency` | ✅ |
| 10 Seed/Swagger/Postman | `docs(api): swagger annotations, seed data and postman collection` | ✅ |
| 11 README & delivery | `docs: complete readme with setup, schema and api reference` (+ N-6 Dockerfile) | ✅ |

Extra fix commits (found by live smoke/demo runs, each verified before commit):
`fix(entity): use SuperBuilder so builders include BaseEntity audit fields`,
plus Phase-11 fixes for the Swagger UI path, JPQL null-parameter typing in
search/list queries, and the checkout stale-inventory concurrency bug
(detected by the Testcontainers concurrency test).

## Definition of Done

- [x] `docker compose up -d` + app start works from the README (Postgres on
      host port 5442 by default; `DB_PORT`/`DB_URL` overridable — see README).
- [x] All endpoints in `docs/07_API_REFERENCE_AND_SAMPLES.md` exist with the
      documented status codes (plus `POST /orders/{id}/cancel` and
      `GET /admin/inventory/low-stock`).
- [x] Role matrix (03 §2) verified by integration test (`rbacMatrix_...`).
- [x] Inventory rules INV-1…INV-7 each covered by tests (unit + integration;
      INV-7 by the 5-thread concurrency test).
- [x] Cart validation runs inside checkout (disabled product → 422 in the
      integration test even though the client skipped `/cart/validate` first —
      the test does call validate for reporting, and a second checkout attempt
      without re-validating still fails).
- [x] Custom exceptions + `GlobalExceptionHandler` + validation annotations throughout.
- [x] No entity returned from any controller; no field injection (constructor
      injection, except `@PersistenceContext` for the checkout `EntityManager`);
      money is `BigDecimal` everywhere.
- [x] `./mvnw clean verify` passes: 34 unit + 6 integration tests, 0 failures.
- [x] README complete (14 sections); curl samples copy-paste verified in the
      demo run (`docs/DEMO_OUTPUT.md`, all 20 steps with expected statuses).
- [x] No secrets committed; `.env.example` present; demo credentials are
      env-overridable defaults.
- [x] Git history: one meaningful commit per phase on `main`, tagged `v1.0.0`.
