# ShopCore — Swatch Presentation Script (quick)

*Total: ~7 minutes. Demo-first. Keep the app already running: frontend http://localhost:3000, backend API http://localhost:18080/api/v1 (or 8080 per your env).*

---

## 0. Opening line (10 seconds)

> “ShopCore is a product-management and order-processing system with three roles — shopper, admin, super admin — and one hard guarantee: **stock can never go negative, even when five people race for the last unit.**”

## 1. The 2-minute pitch (say this, point at the screen)

1. **Problem:** an online store needs shoppers, catalog staff, and an owner — with inventory that only reduces when an order is truly placed.
2. **Stack:** Java 17, Spring Boot 3.3, Spring Data JPA/Hibernate, PostgreSQL 16, Flyway, JWT security, Swagger — layered Controller → Service → Repository, DTOs everywhere, custom exceptions with one global handler.
3. **Roles:** USER shops · ADMIN runs the catalog · SUPER_ADMIN runs users, categories, and sees all orders. Hierarchy enforced by Spring's `RoleHierarchy`, and the DB is re-read on *every* request — demote or disable a user and their next click fails immediately.
4. **The core:** checkout is one transaction — re-validate cart, lock inventory rows in product-id order, check stock, simulate payment, *only then* decrement. Any failure rolls back everything: no order, no stock change, cart intact.

## 2. Live demo (4 minutes — click exactly this)

**As shopper (one-tap “Shopper” on the login page):**
1. Login page → tap **Shopper** *(instant login)*.
2. Open **Electronics** shelf → point at stock bars: “USB-C Hub shows **1 on the shelf**.”
3. Click **Add** on USB-C Hub **three times** → header badge updates live.
4. Open **Cart** → validation banner: *“only 1 left, you asked for 3”* — checkout is blocked before payment.
5. Fix quantity to 1 → **Proceed to checkout** → pick address → **Mock card** → place order.
6. Show success; open the product again — stock dropped 1 → 0. *“Inventory reduced only after the successful order.”*

**As admin (sign out → one-tap “Admin”):**
7. Admin products → **USB-C Hub** → Edit → ADJUST **+5** → Save. *(“Admins manage price and inventory — never below zero.”)*
8. Disable a product → it disappears from the shop, stays in admin list.

**As super admin (one-tap “Super admin”):**
9. Users → promote a shopper to ADMIN → they instantly gain the Admin menu.
10. All orders → show the order you just placed, with price snapshots.

**Failure demo (30 s, curl or UI):**
11. Checkout with the *“Simulate payment failure”* checkbox ticked → **402**, stock and cart unchanged. *“That's the rollback guarantee.”*

## 3. Architecture in one breath (30 seconds)

> “Controllers only take DTOs and `@Valid` input. Services own transactions and throw custom exceptions. One `@RestControllerAdvice` turns every failure into the same JSON error shape. Flyway owns the schema; Hibernate just validates it. Entities never leave the service layer.”

Point at: `V1__init_schema.sql` (10 tables, CHECK stock ≥ 0, one-active-cart partial index), `CheckoutService` (the locked algorithm), `GlobalExceptionHandler`.

## 4. Numbers to quote

- **38 endpoints** (36 spec + cancel-order + low-stock)
- **40 tests green** — 34 unit + 6 integration on real PostgreSQL via Testcontainers
- **Concurrency proof:** 5 threads race for 3 units → exactly 3 succeed, 2 get 409, stock ends at 0
- **Bugs it caught during development:** stale `@Version` under lock contention (fixed by clearing the persistence context before locking), JPQL null-parameter typing (500s), a GET-vs-POST validation bug in the frontend cart page

## 5. Likely examiner questions → one-line answers

| Q | A |
|---|---|
| How do you prevent overselling? | Pessimistic `SELECT … FOR UPDATE` on inventory rows, locked in product-id order inside one transaction + DB `CHECK quantity >= 0` + `@Version` safety net. |
| Why does stock drop only after payment? | Checkout decrements after `PaymentService` succeeds; any exception rolls back the whole transaction — order, stock, cart status together. |
| Why re-validate the cart at checkout? | Prices/stock/disabled flags change asynchronously; the client-side validate is advisory, checkout is authoritative (INV-3). |
| How do role changes apply without re-login? | The JWT filter re-loads the user (role + enabled) from Postgres on every request; the token's role claim is never trusted. |
| Why 404 instead of 403 for other users' orders/addresses? | Ownership masking — don't leak whether someone else's resource exists. |
| Why snapshot price/name on order items? | Order history must survive later catalog edits; products are disabled, never deleted. |
| MySQL or PostgreSQL? | PostgreSQL 16 implemented; MySQL 8 needs driver/Flyway/BIGSERIAL swaps only — pessimistic locking is identical (`FOR UPDATE`). README has the notes. |
| What's missing for production? | Refresh tokens, idempotency keys, email, real payments, rate limiting — deliberately out of scope; assignment = correctness of core flows. |

## 6. Close (10 seconds)

> “ShopCore: correct catalog, correct cart, and checkout you can prove can't oversell — 38 endpoints, 40 green tests, and a UI where every stock number is live. Thank you — happy to take questions.”

---

### Pre-demo checklist (60 s before presenting)
- [ ] Backend: `curl localhost:18080/actuator/health` → `UP` (adjust port to your run)
- [ ] Frontend: http://localhost:3000 loads, one-tap logins work
- [ ] USB-C Hub stock = 1 (admin ADJUST if a previous demo bought it)
- [ ] Swagger tab ready at `/swagger-ui.html` as backup proof of the API
