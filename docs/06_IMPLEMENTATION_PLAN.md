# 06 — Implementation Plan: Build Order, Phases, Checklists

> The AI agent must follow phases **in order**. After each phase: compile (`./mvnw -q clean verify -DskipTests` or with tests when they exist), run the phase's verification, then `git commit` with the given message. Do not start the next phase until the current one is green.

---

## Phase 0 — Project Setup (≈ 30 min)

**Tasks**
1. Generate Spring Boot 3.3.x Maven project, group `com.shopcore`, artifact `product-order-system`, Java 17 (Spring Initializr or manual pom).
2. Add dependencies (TRD §13).
3. Create package skeleton (TRD §2.2) with empty classes/`package-info` where useful.
4. `docker-compose.yml` with `postgres:16` (db `shopcore`, user/pass `shopcore`, port 5432, named volume, healthcheck).
5. `application.yml` (TRD §3), `application-test.yml`, `.env.example`, `.gitignore` (target/, .idea/, .env, *.log).
6. `git init`, first commit.

**Verify:** `docker compose up -d` healthy; app starts (Flyway has no migrations yet → OK or add empty V0).
**Commit:** `chore: bootstrap spring boot project with postgres compose`

## Phase 1 — Database & Entities (≈ 1.5 h)

**Tasks**
1. Write `V1__init_schema.sql` exactly as in 05_BACKEND_SCHEMA.md §3.
2. Enums (`RoleName`, `CartStatus`, `OrderStatus`, `PaymentMethod`, `PaymentStatus`).
3. `BaseEntity`, all 10 entities, relationships LAZY, `@Version` on Inventory.
4. Repositories with queries from schema §5.
5. `JpaAuditingConfig` (`@EnableJpaAuditing`).

**Verify:** app boots with `ddl-auto=validate` (no schema mismatch). Quick `@DataJpaTest` (Testcontainers) saving a category+product+inventory.
**Commit:** `feat(db): add schema migration, entities and repositories`

## Phase 2 — Exceptions, DTO base, Global Handler (≈ 1 h)

**Tasks**
1. `ErrorCode`, `BaseApiException`, all custom exceptions (TRD §2.2) — insufficient inventory carries `List<StockShortage>`, invalid cart carries `List<CartIssue>`.
2. `ErrorResponse`, `FieldErrorDetail`, `PageResponse<T>`.
3. `GlobalExceptionHandler` covering every row of TRD §8.
4. Unit/MockMvc test asserting error JSON shape for validation + not found.

**Commit:** `feat(error): custom exceptions and global exception handler`

## Phase 3 — Security & Auth (≈ 2 h)

**Tasks**
1. `JwtService` (HS256, claims, parse/validate).
2. `CustomUserDetails`, `CustomUserDetailsService` (loads by id/email, maps `enabled`).
3. `JwtAuthenticationFilter`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`.
4. `SecurityConfig`: stateless, filter chain rules (TRD §4), `RoleHierarchy`, `@EnableMethodSecurity`, `PasswordEncoder`, `AuthenticationManager`.
5. `RegisterRequest/LoginRequest/AuthResponse/UserResponse`, `AuthService`, `AuthController` (`register`, `login`, `me`).
6. `DataInitializer`: ensure roles exist, create SUPER_ADMIN from config if no SUPER_ADMIN exists.
7. `OpenApiConfig` with bearer scheme.

**Verify (manual or MockMvc):** register → login → `/auth/me` works; wrong password 401; no token on `/cart` → 401; USER on `/admin/...` → 403 (use a stub endpoint if needed).
**Commit:** `feat(auth): jwt authentication, role hierarchy and seeded super admin`

## Phase 4 — Categories & Products (catalog) (≈ 2 h)

**Tasks**
1. `CategoryService` (list, get, create, update, delete with product-count guard) + `CategoryMapper`.
2. `CategoryController` (public GET) + `SuperAdminCategoryController` (POST/PUT/DELETE, `@PreAuthorize("hasRole('SUPER_ADMIN')")`).
3. `ProductService`: public search (enabled only), get by id; admin: create (Product+Inventory), update, updatePrice, updateStatus, assignCategory, adminSearch.
4. `InventoryService`: `getAvailable`, `setQuantity`, `adjustQuantity` (lock row, never negative → `InvalidOperationException`).
5. `ProductController` (public), `AdminProductController`.
6. Mappers: `ProductMapper` (user view vs admin view).
7. Sort whitelist + pagination validation.

**Verify:** unit tests for ProductService/InventoryService; manual: super admin creates categories, admin creates product with stock, USER lists by category, disabled product hidden.
**Commit:** `feat(catalog): categories, products and inventory management`

## Phase 5 — Addresses (≈ 45 min)

**Tasks:** `AddressRequest/Response`, `AddressService` (ownership checks, default handling), `AddressController`.
**Verify:** CRUD works; another user's address id → 404.
**Commit:** `feat(address): user address management`

## Phase 6 — Cart & Validation (≈ 2 h)

**Tasks**
1. `CartService`: `getOrCreateActiveCart`, `addItem` (merge, cap 100, reject disabled/missing, soft stock check optional), `updateItem`, `removeItem`, `clear`.
2. `CartMapper` → `CartResponse` with `available`, `enabled` per line + `subtotal`.
3. `CartValidationService.validate(cart)` → `CartValidationResponse{valid, issues[], subtotal}`; issue types per TRD; `blocking` flags; reads current stock **without lock** (checkout re-checks with lock).
4. `CartController`: `GET /cart`, `POST /cart/items`, `PUT /cart/items/{itemId}`, `DELETE /cart/items/{itemId}`, `DELETE /cart`, `POST /cart/validate`.

**Verify:** unit tests for all issue types; manual flow.
**Commit:** `feat(cart): cart management and mandatory validation service`

## Phase 7 — Checkout & Orders (≈ 3 h) ⭐ most important

**Tasks**
1. `OrderNumberGenerator` (`ORD-yyyyMMdd-` + 6 random alphanumerics; retry on collision).
2. `PaymentService.pay(order, method, simulateFailure)` (simulated; throws `PaymentFailedException`).
3. `CheckoutService.checkout` implementing TRD §6 **exactly**, single `@Transactional`.
4. `OrderService`: `myOrders`, `myOrder`, `allOrders(filters)`, `orderById` (super admin).
5. `OrderMapper`, `OrderController` (`POST /orders/checkout`, `GET /orders`, `GET /orders/{id}`), `SuperAdminOrderController`.
6. (Nice-to-have) cancel order → restore inventory under lock.

**Verify:** unit tests (success, insufficient stock, empty cart, disabled product, payment failure rollback, price snapshot). Integration test: concurrent checkout of last unit.
**Commit:** `feat(order): transactional checkout with inventory locking`

## Phase 8 — Super Admin User Management (≈ 1 h)

**Tasks:** `UserService.search`, `getById`, `changeRole` (BR-8 rules), `changeStatus` (no self-disable), `SuperAdminUserController`, `UserResponse` with role/enabled/createdAt.
**Verify:** role change affects access after new login; cannot demote self/last super admin; disabled user's existing token stops working (filter re-checks DB).
**Commit:** `feat(admin): super admin user and role management`

## Phase 9 — Tests Hardening (≈ 2 h)

1. Fill test gaps to reach ≥ 20 unit + ≥ 5 integration tests (TRD §11).
2. Integration: full happy path; RBAC matrix table-driven test; insufficient inventory; payment-failure rollback; concurrency test (5 threads, stock 3, 5 attempts → exactly 3 succeed, stock 0).
3. Run `./mvnw clean verify` — must be green.

**Commit:** `test: unit and integration test suites incl. concurrency`

## Phase 10 — Seed Data, Swagger polish, Postman (≈ 1 h)

1. Dev-profile seed (API Design Brief §7), idempotent.
2. Swagger annotations (tags, summaries, examples).
3. Postman collection + environment in `docs/postman/`.

**Commit:** `docs(api): swagger annotations, seed data and postman collection`

## Phase 11 — README & Delivery (≈ 1.5 h)

1. README per API Design Brief §6 (all 14 sections), ER Mermaid diagram, API tables, sample curl from `07_API_REFERENCE_AND_SAMPLES.md`.
2. `docs/` folder: copy these planning documents (optional, shows process).
3. Final checks (see Definition of Done), tag `v1.0.0`, push to GitHub.

**Commit:** `docs: complete readme with setup, schema and api reference`

---

## Definition of Done (final gate)

- [ ] `docker compose up -d && ./mvnw spring-boot:run` works from a clean clone.
- [ ] All endpoints in 07 exist and return documented status codes.
- [ ] Role matrix (03 §2) verified by integration test.
- [ ] Inventory rules INV-1 … INV-7 each have at least one test.
- [ ] Cart validation is invoked inside checkout (assert via test: disabled product → 422 even if client skipped `/cart/validate`).
- [ ] Custom exceptions + `GlobalExceptionHandler` + validation annotations used throughout.
- [ ] No entity returned from any controller; no field injection; no `double` money.
- [ ] `./mvnw clean verify` passes.
- [ ] README complete; sample requests copy-paste work.
- [ ] No secrets committed; `.env.example` present.
- [ ] Git history has meaningful commits per phase.

## Common Pitfalls (agent must avoid)

1. Decrementing stock **before** payment/validation succeeds, or outside the transaction.
2. Locking inventory rows in arbitrary order (deadlocks) — always sort by product id.
3. Returning JPA entities → lazy-loading exceptions / infinite recursion.
4. Trusting `userId` from request body instead of the JWT principal.
5. Using `ddl-auto=update` (must be `validate` + Flyway).
6. `@Data` on entities with bidirectional relations (stack overflow in `toString/hashCode`).
7. Forgetting `open-in-view: false` then relying on lazy loading in controllers.
8. Letting ADMIN access category management or user management (only SUPER_ADMIN).
9. Exposing disabled products to normal users in public endpoints.
10. Hard-deleting products referenced by orders.

## Suggested Timeline

| Day | Phases |
|-----|--------|
| 1 | 0, 1, 2, 3 |
| 2 | 4, 5, 6 |
| 3 | 7, 8 |
| 4 | 9, 10, 11 + self-review (walk through code so you can explain it in the interview) |
