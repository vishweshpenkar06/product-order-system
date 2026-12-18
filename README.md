# ShopCore — Product Management & Order Processing System

[![Java 17](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/17/)
[![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3.x-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Frontend](https://img.shields.io/badge/Next.js%20Portals%20in-repo-0A0A0A?logo=nextdotjs&logoColor=white)](#frontend-portals-in-this-repo)
[![Tests](https://img.shields.io/badge/Tests-40%20passing-brightgreen)](#testing)

> **Role-based product catalog and inventory-safe order processing backend.**
> Shoppers browse by category, manage a cart, and check out. Admins manage products, prices and stock. A super admin governs users, roles and categories, and sees every order. Stock is reduced **only inside the checkout transaction, under a pessimistic row lock** — concurrent shoppers can never oversell the last unit.

| | |
|---|---|
| **Backend (this repo)** | Spring Boot 3.3 · Spring Data JPA / Hibernate 6 · PostgreSQL 16 · Flyway · Spring Security + JWT |
| **Frontend** | Three role portals **in this repo**: `frontend-user/` (store), `frontend-admin/`, `frontend-superadmin/` — Next.js + TypeScript + Tailwind (see [Frontend portals](#frontend-portals-in-this-repo)) |
| **Verify in 60 s** | `./mvnw clean verify` → **40 tests pass** (34 unit + 6 integration incl. a 5-thread no-oversell race) |

## Table of contents

- [Features by role](#features-by-role)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Quick start](#quick-start)
- [Default credentials](#default-credentials)
- [Database schema](#database-schema)
- [Inventory & checkout design](#inventory--checkout-design)
- [API list (38 endpoints)](#api-list-38-endpoints)
- [Sample API requests](#sample-api-requests)
- [Error handling](#error-handling)
- [Testing](#testing)
- [Project structure](#project-structure)
- [Design decisions & assumptions](#design-decisions--assumptions)
- [MySQL instead of PostgreSQL?](#mysql-instead-of-postgresql)
- [Troubleshooting](#troubleshooting)
- [Frontend portals](#frontend-portals-in-this-repo)
- [Troubleshooting](#troubleshooting)
- [Possible improvements](#possible-improvements)

## Features by role

Role hierarchy: **`SUPER_ADMIN > ADMIN > USER`** — each role inherits everything below it. One role per account; registration always lands on `USER`.

### 👤 USER — shopper
- Register / login (JWT, 2-hour token) · `GET /auth/me`
- Browse enabled products by category, search by name, paginate, sort (`name|price|createdAt`)
- Cart: add (merges quantity, cap 100/line), update, remove, clear — one ACTIVE cart, created lazily
- `POST /cart/validate` — every cart problem before payment (insufficient stock, disabled product, price change)
- Addresses: add/list/update/delete, exactly one default
- Checkout against a saved address; **422** empty/invalid cart, **409** insufficient stock, **402** payment failure — all with zero side effects
- Own order history & detail (name/SKU/price/address **snapshots**); cancel a `PLACED` order → stock restored

### 🛠️ ADMIN — catalog & inventory staff *(USER +)*
- Create products (product + inventory row atomically), update name/description/SKU
- Dedicated endpoints: **price**, **inventory** (SET absolute or ADJUST ± delta, never below 0), **enable/disable**, **assign category**
- List all products incl. disabled; low-stock view (`/admin/inventory/low-stock`)

### 👑 SUPER_ADMIN — system owner *(ADMIN +)*
- **Users & roles:** list/search users, promote/demote (`USER ↔ ADMIN ↔ SUPER_ADMIN`), enable/disable accounts — with lock-out protection (cannot demote/disable self; the last super admin is untouchable)
- **Categories:** create/update/delete (delete → 409 while products exist)
- **All orders:** every user's orders, filterable by user/status/date

## Tech stack

| Concern | Choice | Why |
|---|---|---|
| Language | Java 17 LTS | assignment-fixed |
| Framework | Spring Boot 3.3.x (Web, Security 6, Validation, Actuator) | Jakarta namespace, stateless JWT |
| ORM | Spring Data JPA + Hibernate 6 | `ddl-auto=validate` + Flyway owns the schema |
| Database | **PostgreSQL 16** primary (MySQL 8 notes at the end) | `SELECT … FOR UPDATE` semantics, partial indexes |
| Migrations | Flyway (`V1__init_schema.sql`) | schema as code, seeded roles |
| Auth | JWT HS256 (jjwt 0.12.x) + BCrypt | DB re-read per request → role/disable changes apply instantly |
| Docs | springdoc-openapi 2.x | Swagger UI at `/swagger-ui.html` with bearer auth |
| Mapping | hand-written `@Component` mappers | explicit DTO shaping, no MapStruct magic |
| Tests | JUnit 5, Mockito, TestRestTemplate, **Testcontainers** | real Postgres incl. a concurrency race test |

## Architecture

```
Client (browser / Postman / curl)
        │  HTTP + JSON · Authorization: Bearer <JWT>
        ▼
┌────────────────────────────────────────────────────────────────────────┐
│ Controller   HTTP mapping · @Valid · @PreAuthorize · DTOs in/out only  │
│              (entities NEVER leave the service layer)                  │
├────────────────────────────────────────────────────────────────────────┤
│ Service      business rules · transaction boundaries · custom exceptions│
├────────────────────────────────────────────────────────────────────────┤
│ Repository   Spring Data queries · @EntityGraph · PESSIMISTIC_WRITE    │
├────────────────────────────────────────────────────────────────────────┤
│ Entity / DB  PostgreSQL via Flyway-managed schema (validate mode)      │
└────────────────────────────────────────────────────────────────────────┘
Cross-cutting: JwtAuthenticationFilter (re-loads user+role+enabled from DB
on every request) · GlobalExceptionHandler (@RestControllerAdvice) ·
mappers · SecurityUtils (principal from context — body ids never trusted)
```

**Non-negotiables enforced in code:** constructor injection only · `open-in-view=false` · money is `BigDecimal`, time is `Instant` · no `@Data` on entities · no entity in any controller signature · no stack traces in responses · passwords never returned or logged.

## Quick start

Prerequisites: **JDK 17+**, Maven (or the included wrapper), **Docker** (Compose v2).

```bash
# 1 — database (PostgreSQL 16; host port 5442 by default in this repo's compose)
docker compose up -d postgres

# 2 — run (Flyway creates schema + roles; seeders create accounts & demo data)
./mvnw spring-boot:run
#    …or with your own DB coordinates:
DB_URL=jdbc:postgresql://localhost:5432/shopcore DB_USERNAME=shopcore DB_PASSWORD=shopcore ./mvnw spring-boot:run

# 3 — verify it's alive
curl http://localhost:8080/actuator/health        # {"status":"UP"}
open http://localhost:8080/swagger-ui.html        # Authorize → paste a JWT from POST /auth/login
```

No local JDK/Maven? `./docker-mvn.sh clean verify` runs Maven inside a JDK container (helper script in the repo root).

**Full stack with the frontends:** run this backend, then start whichever portal you need from `frontend-user/` (port 3101), `frontend-admin/` (3102) or `frontend-superadmin/` (3103) — each is `npm install && npm run dev`. See [Frontend portals](#frontend-portals-in-this-repo).

## Default credentials

> ⚠️ Demo/development only — override via `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` (see `.env.example`). Never commit real secrets.

| Account | Email | Password | Role |
|---|---|---|---|
| Owner | `superadmin@shopcore.com` | `SuperAdmin@123` | SUPER_ADMIN |
| Demo admin *(dev profile)* | `admin@shopcore.com` | `Admin@1234` | ADMIN |
| Demo shopper *(dev profile)* | `user@shopcore.com` | `User@1234` | USER |

The `dev` profile (active by default) also seeds 4 categories and 12 products — including a **disabled** product, one with **stock 1** (`USB-C Hub`) and one with **stock 0** (`Laptop Stand`) for demos. Seeding is idempotent.

## Database schema

10 tables, created by `src/main/resources/db/migration/V1__init_schema.sql`; Hibernate runs in `validate` mode so entities and DDL must agree or the app refuses to boot.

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

| Table | Purpose | Key rules |
|---|---|---|
| `roles` | USER / ADMIN / SUPER_ADMIN | `CHECK name IN (…)` |
| `users` | accounts, one role each | unique `LOWER(email)`, BCrypt password, `enabled` flag |
| `categories` | product groups | unique name; delete blocked while products exist |
| `products` | catalog items | unique SKU, `CHECK price > 0`, `enabled` flag (never hard-deleted) |
| `inventory` | stock per product (1:1) | `CHECK quantity >= 0`, `@Version` optimistic safety net |
| `cart` | one cart per user | partial unique index: only one `ACTIVE` per user |
| `cart_items` | cart lines | unique `(cart_id, product_id)`, qty 1–100, `price_at_add` for drift detection |
| `addresses` | saved delivery addresses | owner-scoped; single default handled in service |
| `orders` | order header | order number, payment fields, address **text snapshot** |
| `order_items` | order lines | name/SKU/**price snapshots** — later price changes never rewrite history |

```sql
-- stock per product
SELECT p.id, p.name, i.quantity FROM products p JOIN inventory i ON i.product_id = p.id;
-- a user's orders with snapshot lines
SELECT o.order_number, o.total_amount, oi.product_name, oi.quantity
FROM orders o JOIN order_items oi ON oi.order_id = o.id WHERE o.user_id = 2;
```

## Inventory & checkout design

`POST /orders/checkout` runs in **one transaction**:

1. Load the caller's address (404 if missing/not theirs) and ACTIVE cart (422 `CART_EMPTY`).
2. **Re-run cart validation inside checkout** (mandatory — clients cannot skip it): disabled/missing products → 422 `INVALID_CART`. Price drift is a non-blocking warning; checkout always charges the current price.
3. Lock needed `inventory` rows with `PESSIMISTIC_WRITE`, **ordered by product id** → no deadlocks. The persistence context is cleared right before locking so a lock-waiting transaction re-reads fresh quantity/`@Version` instead of failing with a stale optimistic-lock error.
4. Any shortage among the locked rows → **409 `INSUFFICIENT_INVENTORY`** listing every `productId/name/requested/available`. Nothing changes.
5. Build the order (name/SKU/price snapshots + address snapshot), run **simulated payment** (`COD` → `PENDING`, `MOCK_CARD` → `PAID`). Simulated failure (`"simulatePaymentFailure": true`) → **402** and a **full rollback**: no order, no stock change, cart intact.
6. Only now decrement stock, save the order, close the cart (`CHECKED_OUT`). The DB `CHECK (quantity >= 0)` plus the lock make overselling impossible — proven by the 5-thread concurrency test (stock 3 → exactly 3 succeed, 2×409, stock ends at 0).

Adding to cart never reserves stock. Cancelling a `PLACED` order restores stock under the same ordered locks. Full test evidence: `mvn verify` (see [Testing](#testing)).

## API list (38 endpoints)

Base path `/api/v1`. Public: register/login, `GET /categories/**`, `GET /products/**`, Swagger, `/actuator/health`. Everything else needs `Authorization: Bearer <token>`.

| Method & path | Role | Description |
|---|---|---|
| `POST /auth/register` | public | Register (always `USER`) → 201 |
| `POST /auth/login` | public | Login → JWT (`{accessToken, tokenType, expiresInSeconds, user}`) |
| `GET /auth/me` | any auth | Current user |
| `GET /categories` · `GET /categories/{id}` | public | Category read |
| `GET /products?categoryId&q&page&size&sort` | public | Enabled products, paged/sorted (`sort=name\|price\|createdAt`) |
| `GET /products/{id}` | public | Enabled product detail (disabled → 404) |
| `GET /cart` | USER+ | View cart (created lazily) |
| `POST /cart/items` | USER+ | Add item `{productId, quantity}` — merges, no stock reservation |
| `PUT /cart/items/{itemId}` | USER+ | Update line quantity |
| `DELETE /cart/items/{itemId}` | USER+ | Remove line |
| `DELETE /cart` | USER+ | Clear cart → 204 |
| `POST /cart/validate` | USER+ | `{valid, issues[], subtotal}` — blocking vs warning issues |
| `POST /addresses` · `GET /addresses` | USER+ | Add / list own addresses |
| `PUT /addresses/{id}` · `DELETE /addresses/{id}` | USER+ | Update / delete own (else 404) |
| `POST /orders/checkout` | USER+ | Validate → lock → stock check → pay → decrement → **201** |
| `GET /orders` · `GET /orders/{id}` | USER+ | Own orders (newest first) |
| `POST /orders/{id}/cancel` | USER+ | Cancel `PLACED` order, restore stock |
| `GET /admin/products?status=ALL\|ENABLED\|DISABLED&categoryId&q&page&size&sort` | ADMIN+ | All products incl. disabled |
| `POST /admin/products` | ADMIN+ | Create product + initial stock → 201 |
| `PUT /admin/products/{id}` | ADMIN+ | Update name/description/SKU |
| `PATCH /admin/products/{id}/price` | ADMIN+ | Change price |
| `PATCH /admin/products/{id}/inventory` | ADMIN+ | `{mode: SET\|ADJUST, quantity}` — never below 0 |
| `PATCH /admin/products/{id}/status` | ADMIN+ | Enable / disable |
| `PATCH /admin/products/{id}/category` | ADMIN+ | Assign category |
| `GET /admin/inventory/low-stock?threshold=5` | ADMIN+ | Low-stock list, lowest first |
| `GET /super-admin/users?role&enabled&q&page&size` | SUPER_ADMIN | Search users |
| `GET /super-admin/users/{id}` | SUPER_ADMIN | User detail |
| `PATCH /super-admin/users/{id}/role` | SUPER_ADMIN | Promote/demote (self & last-super-admin protected) |
| `PATCH /super-admin/users/{id}/status` | SUPER_ADMIN | Enable/disable account |
| `POST /super-admin/categories` | SUPER_ADMIN | Create category → 201 |
| `PUT /super-admin/categories/{id}` | SUPER_ADMIN | Update category |
| `DELETE /super-admin/categories/{id}` | SUPER_ADMIN | Delete (409 if it has products) |
| `GET /super-admin/orders?userId&status&from&to&page&size` | SUPER_ADMIN | All orders, filtered |
| `GET /super-admin/orders/{id}` | SUPER_ADMIN | Any order detail |

## Sample API requests

Full flow (capture tokens from login responses):

```bash
BASE=http://localhost:8080/api/v1

# 1) Login as seeded super admin
SA=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"superadmin@shopcore.com","password":"SuperAdmin@123"}' | jq -r .accessToken)

# 2) Create a category, register a shopper
curl -s -X POST $BASE/super-admin/categories -H "Authorization: Bearer $SA" -H 'Content-Type: application/json' \
  -d '{"name":"Electronics","description":"Gadgets"}'
curl -s -X POST $BASE/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Asha Rao","email":"asha@example.com","password":"Passw0rd123"}'

# 3) Admin creates a product with stock 5 (demo admin account)
AD=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@shopcore.com","password":"Admin@1234"}' | jq -r .accessToken)
curl -s -X POST $BASE/admin/products -H "Authorization: Bearer $AD" -H 'Content-Type: application/json' \
  -d '{"name":"Wireless Mouse","description":"Ergonomic","sku":"MOU-001","price":599.00,"categoryId":1,"initialStock":5,"enabled":true}'

# 4) Shopper: login, address, cart, validate, checkout
US=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"asha@example.com","password":"Passw0rd123"}' | jq -r .accessToken)
curl -s -X POST $BASE/addresses -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"fullName":"Asha Rao","line1":"12 MG Road","city":"Mumbai","state":"Maharashtra","postalCode":"400001","country":"India","phone":"9876543210","isDefault":true}'
curl -s -X POST $BASE/cart/items -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{"productId":1,"quantity":2}'
curl -s -X POST $BASE/cart/validate -H "Authorization: Bearer $US"          # {"valid":true,...}
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"MOCK_CARD"}'                          # 201, stock 5→3, snapshots saved

# 5) Failure demos — nothing changes on failure
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"MOCK_CARD","simulatePaymentFailure":true}'  # 402 PAYMENT_FAILED
curl -s -X POST $BASE/cart/items -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{"productId":1,"quantity":99}'
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"COD"}'                                # 409 INSUFFICIENT_INVENTORY

# 6) Authorization failures
curl -i -X POST $BASE/admin/products -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{}'  # 403 FORBIDDEN
curl -i $BASE/cart                                                        # 401 UNAUTHORIZED (no token)
```

A complete captured live run (login → catalog → checkout → 409 → 402 → RBAC) is in [`docs/DEMO_OUTPUT.md`](docs/DEMO_OUTPUT.md). A ready-to-import Postman collection mirrors these flows (login requests auto-save tokens): [`docs/postman/ShopCore.postman_collection.json`](docs/postman/ShopCore.postman_collection.json) + environment file alongside it.

## Error handling

Every failure returns the same shape — **no stack traces, no SQL**:

```json
{
  "timestamp": "2026-12-17T10:21:00Z",
  "status": 409,
  "error": "Conflict",
  "code": "INSUFFICIENT_INVENTORY",
  "message": "Insufficient inventory for 1 product(s)",
  "path": "/api/v1/orders/checkout",
  "fieldErrors": [],
  "details": [{ "productId": 1, "productName": "Wireless Mouse", "requested": 3, "available": 1 }]
}
```

| HTTP | `code` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Bean-validation failures (with `fieldErrors[]`) |
| 400 | `MALFORMED_REQUEST` | Unparseable JSON / wrong types |
| 401 | `UNAUTHORIZED` · `INVALID_CREDENTIALS` · `ACCOUNT_DISABLED` | No/expired token · bad login · disabled account |
| 403 | `FORBIDDEN` | Authenticated but insufficient role |
| 404 | `RESOURCE_NOT_FOUND` | Missing — or not owned by the caller (by design) |
| 402 | `PAYMENT_FAILED` | Simulated payment failure (fully rolled back) |
| 409 | `DUPLICATE_RESOURCE` · `DATA_CONFLICT` · `INVALID_OPERATION` · `CONCURRENT_MODIFICATION` | Duplicate email/SKU/category · DB conflict · business rule · optimistic-lock retry |
| 409 | `INSUFFICIENT_INVENTORY` | Checkout shortage (`details[]` lists every short line) |
| 422 | `CART_EMPTY` · `INVALID_CART` · `PRODUCT_DISABLED` | Empty cart · blocking cart issues · disabled product |

## Testing

```bash
./mvnw clean verify      # 40 tests: 34 unit + 6 integration, all green
```

| Suite | Covers |
|---|---|
| Unit (Mockito, 34) | cart add/merge/cap/disabled rules · every cart-validation issue type · inventory SET/ADJUST never-negative · checkout success / insufficient / empty / disabled / payment-failure / wrong-address · super-admin lock-out rules (BR-8) · product rules · exception-handler mapping |
| Integration (Testcontainers Postgres, 6) | full happy path register→browse→cart→address→checkout→stock reduced · RBAC matrix (USER→admin 403, ADMIN→super-admin 403, anonymous 401) · insufficient-stock 409 unchanged · payment-failure rollback (402) · disabled-product validate + checkout 422 · **concurrency: 5 threads race for 3 units → exactly 3 succeed, stock ends at 0** |

> Running on Docker 29+? The suite pins `api.version=1.44` via surefire (`pom.xml`) — newer daemons reject docker-java's default API 1.32. Integration tests need a Docker daemon; unit tests do not.

## Project structure

```
src/main/java/com/shopcore/
├── ShopCoreApplication.java
├── config/      SecurityConfig · OpenApiConfig · DataInitializer · DevDataInitializer · JpaAuditingConfig
├── security/    JwtService · JwtAuthenticationFilter · CustomUserDetails(Service) · 401/403 JSON handlers
├── controller/  Auth · Category · Product · Cart · Address · Order · AdminProduct · AdminInventory
│                SuperAdminUser · SuperAdminCategory · SuperAdminOrder        (10 controllers, 38 endpoints)
├── service/     Auth · User · Category · Product · Inventory · Cart · CartValidation
│                Address · Order · Checkout · Payment (simulated)             (11 services)
├── repository/  User · Role · Category · Product · Inventory · Cart · CartItem · Address · Order · OrderItem
├── entity/      BaseEntity + 10 entities (LAZY, @Version on Inventory)
├── enums/       RoleName · CartStatus · OrderStatus · PaymentMethod · PaymentStatus · CartIssueType · InventoryMode
├── dto/         request/ (15) · response/ (ErrorResponse, PageResponse, CartIssue, …)
├── mapper/      User · Category · Product · Cart · Address · Order
├── exception/   ErrorCode · BaseApiException + 11 specifics · GlobalExceptionHandler
└── util/        OrderNumberGenerator · SecurityUtils
src/main/resources/db/migration/V1__init_schema.sql   ← the only schema source (Flyway)
docs/            01_PRD · 02_TRD · 03_APP_FLOW · 04_API_DESIGN_BRIEF · 05_BACKEND_SCHEMA
                 06_IMPLEMENTATION_PLAN · 07_API_REFERENCE_AND_SAMPLES · ASSUMPTIONS · PROGRESS · DEMO_OUTPUT
docker-compose.yml   Dockerfile   .env.example
frontend-user/       Next.js store portal (USER)        → :3101
frontend-admin/      Next.js admin portal (ADMIN)       → :3102
frontend-superadmin/ Next.js control portal (SUPER_ADMIN) → :3103
```

## Design decisions & assumptions

Full list in [`docs/ASSUMPTIONS.md`](docs/ASSUMPTIONS.md). Highlights:

- **One role per user** (`users.role_id`); hierarchy via Spring `RoleHierarchy`; DB re-read per request so demotions/disables take effect on the very next call — never trust the role claim in the token.
- **Registration always creates `USER`**; elevation only via super-admin.
- **Payment is simulated:** `COD` → order `PLACED` with `paymentStatus=PENDING`; `MOCK_CARD` → `PAID`; `simulatePaymentFailure=true` forces 402 + rollback (demo knob for reviewers).
- **Snapshots everywhere:** order items freeze name/SKU/price; orders freeze the shipping-address text — later catalog edits never rewrite history. Products are disabled, never hard-deleted.
- **`PRICE_CHANGED` is a warning, not a block** (detected via `cart_items.price_at_add`); checkout charges the current price.
- **Ownership failures return 404**, not 403, to avoid leaking other users' resource existence.
- **MySQL or PostgreSQL?** PostgreSQL is the implemented target. For MySQL 8: swap driver/URL, use `flyway-mysql`, replace `BIGSERIAL`/`TIMESTAMPTZ` with `BIGINT AUTO_INCREMENT`/`DATETIME(6)`, keep the `CHECK` constraints (MySQL 8.0.16+) — the pessimistic-lock checkout works unchanged via `SELECT … FOR UPDATE`. (Detail in `docs/02_TRD.md` §14.)


## Frontend portals (in this repo)

Three separate Next.js apps, one per role — each with its own gated login (wrong role is signed straight back out), theme accent, and only that role's screens:

| Folder | Portal | Port | Screens |
|---|---|---|---|
| `frontend-user/` | 🟠 Store (USER) | 3101 | Landing, categories, product pages, cart, checkout, addresses, my orders |
| `frontend-admin/` | 🟢 Admin (ADMIN+) | 3102 | Dashboard → products list/filter, create, edit (price/inventory/status/category), low-stock |
| `frontend-superadmin/` | 🟤 Control (SUPER_ADMIN) | 3103 | Users & roles, categories CRUD, all orders |

```bash
cd frontend-user        # or frontend-admin / frontend-superadmin
cp .env.example .env.local   # NEXT_PUBLIC_API_URL=http://localhost:18080/api/v1 (match your backend port)
npm install && npm run dev   # 3101 / 3102 / 3103 respectively
```

Demo logins are one-tap buttons on each portal's sign-in page (shopper / admin / super admin seeded accounts above).

## Troubleshooting

| Symptom | Fix |
|---|---|
| `port is already allocated` (5432/8080) | `DB_PORT=5442 docker compose up -d postgres` and run the app with `DB_URL=jdbc:postgresql://localhost:5442/shopcore` (or `SERVER_PORT=18080`) |
| App fails with schema/validation errors | Run Flyway first — `ddl-auto` is `validate` by design. `docker compose down -v` resets a dirty dev DB |
| `401` right after login | Token expired (120 min) or account disabled — login again; check `GET /auth/me` |
| Tests fail: “client version 1.32 is too old” | Docker 29+ vs docker-java default API — the pom already pins `api.version=1.44`; don't remove it |
| Testcontainers can't find Docker | Start Docker Desktop/daemon; on a remote daemon set `DOCKER_HOST` |
| Swagger shows 401 on `/swagger-ui.html` | The path is permitted explicitly in `SecurityConfig` — if you edited it, keep `/swagger-ui.html` alongside `/swagger-ui/**` |
| No JDK 17 locally | Use `./docker-mvn.sh clean verify` (containerised Maven) or the `Dockerfile` |

## Possible improvements

Idempotency-Key on checkout · refresh tokens & password reset · order lifecycle beyond PLACED/CANCELLED (ship/deliver, expiry) · soft stock reservations with TTL · audit logging & rate limiting · cursor pagination for catalog reads · CI pipeline (service-container Postgres) · production hardening (TLS, secrets manager, profiles per environment). Intentionally out of scope here: real payment gateway, email/SMS, file uploads, multi-warehouse, tax/discount engines — correctness of the core flows first, per the assignment.
