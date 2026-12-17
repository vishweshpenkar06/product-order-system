# ShopCore — Product Management & Order Processing System

[![Java 17](https://img.shields.io/badge/Java-17-orange)](#) [![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3.x-brightgreen)](#) [![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-blue)](#)

A role-based product catalog and inventory-safe order processing backend built with **Spring Boot 3.3, Spring Data JPA/Hibernate and PostgreSQL 16**. Shoppers browse by category, manage a cart, save addresses and check out; admins maintain products, prices and stock; a super admin governs users, roles, categories and sees every order. Stock is only reduced inside the checkout transaction under a pessimistic row lock, so concurrent shoppers can never oversell the last unit. There is no frontend — the interface is the REST API, Swagger UI, and the included Postman collection.

## Features by role

**USER (shopper)**
- Register / login with JWT; `GET /auth/me`
- Browse enabled products by category, search by name, paginate and sort
- Cart: add (merging), update, remove, clear; one ACTIVE cart created lazily
- `POST /cart/validate` reports every cart problem before payment
- Addresses: add/list/update/delete, single default
- Checkout against saved address; own orders list/detail; cancel a placed order (stock restored)

**ADMIN (catalog & inventory staff)** — everything a USER can do, plus:
- Create/edit products (with initial stock), change price, set/adjust inventory (never below 0)
- Enable/disable products, assign categories, list disabled products, low-stock view

**SUPER_ADMIN (system owner)** — everything an ADMIN can do, plus:
- List/search users, promote/demote roles, enable/disable accounts (with lock-out protection)
- Category CRUD (delete blocked while the category has products)
- View all orders across users with filters

## Tech stack

| Concern | Choice |
|---|---|
| Language / build | Java 17, Maven (wrapper included) |
| Framework | Spring Boot 3.3.x (Web, Spring Security 6, Validation, Actuator) |
| Persistence | Spring Data JPA + Hibernate 6, PostgreSQL 16, Flyway migrations, `ddl-auto=validate` |
| Auth | Stateless JWT (HS256, jjwt 0.12.x), BCrypt passwords, role hierarchy |
| API docs | springdoc-openapi 2.x (Swagger UI) |
| Boilerplate | Lombok (entities use getters/setters/builders — no `@Data`) |
| Testing | JUnit 5, Mockito, MockMvc/TestRestTemplate, Testcontainers (PostgreSQL) |

## Architecture

```
Client (Postman / Swagger / curl)
        │  HTTP + JSON (Bearer JWT)
        ▼
Controller ── @Valid, @PreAuthorize, DTOs only (no entities, no business logic)
   │
Service ───── business rules, @Transactional boundary on every write
   │
Repository ── Spring Data JPA queries, pessimistic locks, EntityGraphs
   │
Entity / DB ─ PostgreSQL via Flyway-managed schema
```
Cross-cutting: `JwtAuthenticationFilter` (re-reads user/role/enabled from DB per request), `GlobalExceptionHandler` (`@RestControllerAdvice`), hand-written mappers, `SecurityUtils` for the authenticated principal (ids in request bodies are never trusted).

Package tree (`com.shopcore`): `config` (security, OpenAPI, seeders, auditing) · `security` (JWT, filter, handlers) · `controller` (10) · `service` (11) · `repository` (10) · `entity` (10 + `BaseEntity`) · `enums` (7) · `dto/request` + `dto/response` · `mapper` (6) · `exception` (13) · `util`.

## Quick start

Prerequisites: JDK 17+, Maven (or the wrapper), Docker with Compose.

```bash
# 1. Database (PostgreSQL 16 on host port 5442 by default — override with DB_PORT=5432
#    if 5442 is taken on your machine, and set DB_URL accordingly)
docker compose up -d postgres

# 2. Run the app (Flyway creates the schema; seeders create accounts/data)
DB_URL=jdbc:postgresql://localhost:5442/shopcore ./mvnw spring-boot:run

# Swagger UI:  http://localhost:8080/swagger-ui.html   (click Authorize, paste a JWT)
# Health:      http://localhost:8080/actuator/health
```

No local JDK/Maven? `./docker-mvn.sh clean verify` runs Maven in a JDK container (helper script).

Full stack instead (app + DB containers): `docker compose --profile full up --build`

## Default credentials

Demo/development only — change via environment variables (`SUPER_ADMIN_EMAIL`, `SUPER_ADMIN_PASSWORD`, see `.env.example`).

| Account | Email | Password | Role |
|---|---|---|---|
| Owner | `superadmin@shopcore.com` | `SuperAdmin@123` | SUPER_ADMIN |
| Demo admin (dev profile) | `admin@shopcore.com` | `Admin@1234` | ADMIN |
| Demo shopper (dev profile) | `user@shopcore.com` | `User@1234` | USER |

The `dev` profile (active by default) also seeds 4 categories and 12 products — including a disabled product, one with stock 1 (`USB-C Hub`) and one with stock 0 for demos. Seeding is idempotent.

## Database schema

Tables: `roles`, `users`, `categories`, `products`, `inventory`, `cart`, `cart_items`, `addresses`, `orders`, `order_items` — created by `src/main/resources/db/migration/V1__init_schema.sql` (Flyway; Hibernate validates mappings at startup).

```mermaid
erDiagram
    ROLES ||--o{ USERS : "has"
    USERS ||--o{ ADDRESSES : "owns"
    USERS ||--o{ CARTS : "owns"
    USERS ||--o{ ORDERS : "places"
    CATEGORIES ||--o{ PRODUCTS : "groups"
    PRODUCTS ||--|| INVENTORY : "stock"
    CARTS ||--o{ CART_ITEMS : "contains"
    PRODUCTS ||--o{ CART_ITEMS : "referenced by"
    ORDERS ||--o{ ORDER_ITEMS : "contains"
    PRODUCTS ||--o{ ORDER_ITEMS : "referenced by (snapshot)"
    ADDRESSES ||--o{ ORDERS : "ship to (snapshot copied)"
```

Key constraints: case-insensitive unique email (`LOWER(email)` index), unique SKU/category name, `price > 0`, `inventory.quantity >= 0`, quantity 1–100 per cart line, one ACTIVE cart per user (partial unique index), one line per product per cart, order items keep name/SKU/price snapshots.

Example queries:

```sql
SELECT p.id, p.name, i.quantity FROM products p JOIN inventory i ON i.product_id = p.id;
SELECT o.order_number, o.total_amount, oi.product_name, oi.quantity
FROM orders o JOIN order_items oi ON oi.order_id = o.id WHERE o.user_id = 2;
```

## Inventory & checkout design

Checkout (`POST /orders/checkout`) runs in **one transaction**:

1. Load the caller's address (404 if not theirs) and ACTIVE cart (422 `CART_EMPTY` if none/empty).
2. **Re-run cart validation inside checkout** (mandatory — INV-3): disabled/missing products → 422 `INVALID_CART`. Price drift is a non-blocking warning; checkout charges the current price.
3. Lock the needed `inventory` rows with `PESSIMISTIC_WRITE`, **ordered by product id** (deadlock-free). The persistence context is cleared first so waiters re-read fresh quantity/`@Version` values after the lock — otherwise they'd fail with optimistic-lock errors instead of a clean stock check.
4. Compare every line against locked stock: any shortage → 409 `INSUFFICIENT_INVENTORY` listing `productId/name/requested/available`; nothing changes.
5. Build the order with name/SKU/price snapshots and the address snapshot, then run the simulated payment (`COD` → `PENDING`, `MOCK_CARD` → `PAID`). Simulated failure → 402 and **full rollback**: no order, no stock change, cart intact.
6. Only now decrement stock, save the order, and close the cart (`CHECKED_OUT`). The DB `CHECK (quantity >= 0)` plus the lock make overselling impossible, which the concurrency integration test proves (5 threads, stock 3 → exactly 3 succeed).

Adding to cart never reserves stock. Cancelling a `PLACED` order restores stock under the same ordered locks.

## API list

Base path `/api/v1`. Public: register/login, `GET /categories/**`, `GET /products/**`, Swagger, `/actuator/health`.

| Method & path | Role | Description |
|---|---|---|
| `POST /auth/register` · `POST /auth/login` · `GET /auth/me` | public / any | Register (USER), login → JWT, current user |
| `GET /categories`, `GET /categories/{id}` | public | Category read |
| `GET /products?categoryId&q&page&size&sort`, `GET /products/{id}` | public | Enabled products only (disabled → 404) |
| `GET /cart` · `POST /cart/items` · `PUT /cart/items/{itemId}` · `DELETE /cart/items/{itemId}` · `DELETE /cart` | USER+ | Cart CRUD (merge-on-add, cap 100) |
| `POST /cart/validate` | USER+ | Report every cart issue (blocking vs warning) |
| `POST/GET/PUT/DELETE /addresses[/{id}]` | USER+ | Caller-scoped addresses, single default |
| `POST /orders/checkout` | USER+ | Validate + lock + pay (simulated) + decrement → 201 |
| `GET /orders`, `GET /orders/{id}` | USER+ | Own orders |
| `POST /orders/{id}/cancel` | USER+ | Cancel own PLACED order, restore stock |
| `GET/POST /admin/products`, `PUT /admin/products/{id}` | ADMIN+ | All products incl. disabled; create/update |
| `PATCH /admin/products/{id}/price` · `/inventory` · `/status` · `/category` | ADMIN+ | Price, stock SET/ADJUST, enable/disable, category |
| `GET /admin/inventory/low-stock?threshold=5` | ADMIN+ | Low-stock list |
| `GET /super-admin/users`, `GET /super-admin/users/{id}` | SUPER_ADMIN | User search/detail |
| `PATCH /super-admin/users/{id}/role` · `/status` | SUPER_ADMIN | Role/status (self/last-super-admin protected) |
| `POST/PUT/DELETE /super-admin/categories[/{id}]` | SUPER_ADMIN | Category management (delete → 409 if products exist) |
| `GET /super-admin/orders`, `GET /super-admin/orders/{id}` | SUPER_ADMIN | All orders with `userId/status/from/to` filters |

## Sample API requests

Full flow (tokens captured from login responses):

```bash
BASE=http://localhost:8080/api/v1

# Login as seeded super admin, create a category + product
SA=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"superadmin@shopcore.com","password":"SuperAdmin@123"}' | jq -r .accessToken)
curl -s -X POST $BASE/super-admin/categories -H "Authorization: Bearer $SA" -H 'Content-Type: application/json' \
  -d '{"name":"Electronics","description":"Gadgets"}'
curl -s -X POST $BASE/admin/products -H "Authorization: Bearer $SA" -H 'Content-Type: application/json' \
  -d '{"name":"Wireless Mouse","description":"Ergonomic","sku":"MOU-001","price":599.00,"categoryId":1,"initialStock":5,"enabled":true}'

# Register + login a shopper, address, cart, validate, checkout
curl -s -X POST $BASE/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Asha Rao","email":"asha@example.com","password":"Passw0rd123"}'
US=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"asha@example.com","password":"Passw0rd123"}' | jq -r .accessToken)
curl -s -X POST $BASE/addresses -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"fullName":"Asha Rao","line1":"12 MG Road","city":"Mumbai","state":"Maharashtra","postalCode":"400001","country":"India","phone":"9876543210","isDefault":true}'
curl -s -X POST $BASE/cart/items -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{"productId":1,"quantity":2}'
curl -s -X POST $BASE/cart/validate -H "Authorization: Bearer $US"
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"MOCK_CARD"}'        # 201, stock reduced, snapshots saved
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"MOCK_CARD","simulatePaymentFailure":true}'   # 402, nothing changes
```

A complete captured run lives in [`docs/DEMO_OUTPUT.md`](docs/DEMO_OUTPUT.md). A ready-to-import Postman collection mirrors these flows (login requests auto-save tokens to collection variables): [`docs/postman/ShopCore.postman_collection.json`](docs/postman/ShopCore.postman_collection.json) + `ShopCore.local.postman_environment.json`.

## Error handling

Every failure returns the same shape — no stack traces, no SQL:

```json
{
  "timestamp": "2026-12-17T10:21:00Z", "status": 409, "error": "Conflict",
  "code": "INSUFFICIENT_INVENTORY", "message": "Insufficient inventory for 1 product(s)",
  "path": "/api/v1/orders/checkout", "fieldErrors": [],
  "details": [{ "productId": 1, "productName": "Wireless Mouse", "requested": 3, "available": 1 }]
}
```

Codes: `VALIDATION_FAILED` (400, with `fieldErrors[]`), `MALFORMED_REQUEST` (400), `UNAUTHORIZED` / `INVALID_CREDENTIALS` / `ACCOUNT_DISABLED` (401), `FORBIDDEN` (403), `RESOURCE_NOT_FOUND` (404, also for other users' resources), `DUPLICATE_RESOURCE` / `DATA_CONFLICT` / `INVALID_OPERATION` / `CONCURRENT_MODIFICATION` (409), `INSUFFICIENT_INVENTORY` (409), `CART_EMPTY` / `INVALID_CART` / `PRODUCT_DISABLED` (422), `PAYMENT_FAILED` (402), `INTERNAL_ERROR` (500; stack trace logged server-side only).

## Testing

```bash
./mvnw clean verify        # 34 unit tests + 6 integration tests (Testcontainers Postgres)
```

- **Unit (Mockito):** cart add/merge/cap/disabled rules, every cart-validation issue type, inventory SET/ADJUST never-negative, checkout success/insufficient/empty/disabled/payment-failure/address-ownership, super-admin BR-8 lock-out rules, product rules, exception-handler mapping.
- **Integration (real PostgreSQL):** full happy path (register → browse → cart → address → checkout → stock reduced), RBAC matrix (USER→admin 403, ADMIN→super-admin 403, anonymous 401), insufficient-stock 409 with unchanged stock, payment-failure rollback (402, stock/cart intact), disabled-product validation + checkout 422, and the **concurrency test** (5 threads race for 3 units → exactly 3 succeed, stock ends at 0).

Note: integration tests need Docker. On Docker 29+ the suite pins `api.version=1.44` (surefire argLine in `pom.xml`) because the docker-java client otherwise defaults to API 1.32, which new daemons reject.

## Design decisions & assumptions

See [`docs/ASSUMPTIONS.md`](docs/ASSUMPTIONS.md) for the full list. Highlights: one role per user with hierarchy enforced by Spring's `RoleHierarchy` and re-read from DB on every request (disabling/role changes apply immediately); register always creates `USER`; payment is simulated (`COD` = PENDING, `MOCK_CARD` = PAID, `simulatePaymentFailure` demos rollback); order items snapshot name/SKU/price and orders snapshot the shipping address text; products are disabled rather than deleted so order history stays intact; ownership failures return 404; `PRICE_CHANGED` is a non-blocking warning detected via `cart_items.price_at_add`.

PostgreSQL is the target; MySQL 8 notes (driver/URL, `flyway-mysql`, `BIGINT AUTO_INCREMENT`/`DATETIME(6)`, `SELECT … FOR UPDATE` works the same) are in `docs/02_TRD.md` §14.

## Possible improvements

Idempotency-Key on checkout; refresh tokens and password reset; per-user carts → guest carts; richer order lifecycle (ship/deliver states, expiry); soft reservations with TTL; audit logging and rate limiting; pagination of the product list with cursor stability under concurrent writes; a `DataInitializer`-free production seed story (Flyway seed users with pre-hashed passwords via config); CI pipeline running `./mvnw verify` with a service-container Postgres instead of Testcontainers.
