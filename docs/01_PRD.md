# 01 — PRD: Product Management & Order Processing System

> Paste this file into the AI coding agent as context. It defines WHAT is being built and WHY.
> Where this document and the Technical Requirements (02_TRD.md) overlap, the TRD wins on technology, this PRD wins on behaviour.

---

## 1. App Name & Tagline

- **Name:** `ShopCore` (repository name: `product-order-system`)
- **Tagline:** Role-based product catalog and inventory-safe order processing backend.

## 2. Context

This is a **Round-2 backend assignment**. It is **not** meant to be production-ready. The evaluator looks for:

1. Correctness of core flows (catalog, cart, checkout, inventory).
2. Clean layered architecture (Controller → Service → Repository → Entity, with DTOs).
3. Role-based access control (USER, ADMIN, SUPER_ADMIN).
4. Custom exceptions + global exception handling + validation annotations.
5. A clear GitHub repo: README (setup, DB schema, API list) and sample API requests.

There is **no frontend**. The "users" of the system interact through REST APIs (Postman / curl / Swagger UI).

## 3. Problem Statement

An online store needs a backend where:

- Shoppers browse products by category, manage a cart, save addresses and place orders.
- Staff (admins) maintain the catalog: products, prices, stock, availability and category assignment.
- A super admin governs users, roles, categories and has visibility into every order.
- Stock must never go negative and must only be reduced when an order is truly placed, even when several shoppers check out at the same time.

## 4. Target Users (Roles)

| Role | Who | Summary |
|------|-----|---------|
| `USER` | Shopper | Browse, cart, addresses, checkout, own orders |
| `ADMIN` | Catalog / inventory staff | Everything USER can do **plus** product + inventory management |
| `SUPER_ADMIN` | System owner | Everything ADMIN can do **plus** user/role management, category management, all orders |

**Role hierarchy:** `SUPER_ADMIN > ADMIN > USER` (a higher role inherits every permission of a lower one).

## 5. Core Features (Must Have)

### 5.1 Authentication & Accounts
- F-01 Register (always creates role `USER`).
- F-02 Login with email + password → returns JWT access token.
- F-03 `GET /auth/me` returns the authenticated user and role.
- F-04 A default `SUPER_ADMIN` is seeded at startup (credentials from environment variables).
- F-05 Disabled users cannot log in or use an existing token.

### 5.2 USER capabilities
- F-10 View products, filter by category, search by name, paginate, sort. Only **enabled** products are visible to USER.
- F-11 View single product details including `inStock` / available quantity.
- F-12 Cart: add item, update quantity, remove item, clear cart, view cart.
- F-13 Cart validation endpoint (`POST /cart/validate`) that reports every problem in the cart (disabled product, insufficient stock, price change).
- F-14 Addresses: add, list, update, delete; mark one as default.
- F-15 Checkout & place order — succeeds only if inventory is sufficient for **every** line.
- F-16 View own orders and order details.

### 5.3 ADMIN capabilities (plus all USER)
- F-20 Create product (name, description, SKU, price, category, initial stock, enabled flag).
- F-21 Update product details.
- F-22 Manage price (dedicated endpoint).
- F-23 Manage inventory (set absolute quantity, or adjust by +/- delta; never below 0).
- F-24 Enable / disable product.
- F-25 Assign / change a product's category.
- F-26 List all products including disabled ones.

### 5.4 SUPER_ADMIN capabilities (plus all ADMIN)
- F-30 List / view users, with filters (role, status, search).
- F-31 Change a user's role (USER ↔ ADMIN ↔ SUPER_ADMIN).
- F-32 Enable / disable a user account.
- F-33 Category CRUD (create, update, delete, list).
- F-34 View **all** orders (all users), filter by status/user/date, view any order detail.

## 6. Inventory Rules (Hard Requirements)

| # | Rule |
|---|------|
| INV-1 | Inventory is reduced **only after** an order is successfully placed (inside the same DB transaction as order creation). |
| INV-2 | Checkout **fails** (HTTP 409) if inventory is insufficient for any cart line. Nothing is changed in that case (no order, no stock change). |
| INV-3 | **Cart validation before payment is mandatory.** Checkout always re-runs validation internally; it cannot be skipped by the client. |
| INV-4 | Stock can never become negative (enforced in code **and** by a DB `CHECK` constraint). |
| INV-5 | Adding to the cart does **not** reserve or reduce stock. |
| INV-6 | Disabled products cannot be added to a cart and make checkout fail if already in the cart. |
| INV-7 | Concurrent checkouts for the same product must not oversell (pessimistic row lock on inventory rows). |

## 7. Business Rules

- BR-1 Email is unique (case-insensitive). SKU is unique. Category name is unique.
- BR-2 Price must be > 0. Quantity in cart must be ≥ 1 and ≤ 100 per line.
- BR-3 A user has **one ACTIVE cart** at a time; it is created lazily.
- BR-4 Order items **snapshot** product name, SKU and unit price at the time of purchase; later price changes do not change old orders.
- BR-5 Order also snapshots the shipping address text.
- BR-6 Checkout requires a saved address belonging to the caller.
- BR-7 Deleting a category that still has products is rejected (409).
- BR-8 A SUPER_ADMIN cannot demote or disable **themselves** (prevents lock-out). The last SUPER_ADMIN cannot be demoted.
- BR-9 Payment is **simulated**: `paymentMethod` is `COD` or `MOCK_CARD`; `MOCK_CARD` always succeeds unless the request sets `simulatePaymentFailure=true` (used to demo rollback). No real gateway.
- BR-10 Products are never hard-deleted by ADMIN; they are disabled. (Keeps order history intact.)

## 8. Nice-to-Have (only after everything above works)

- N-1 Cancel order (status `PLACED` → `CANCELLED`) and restore inventory.
- N-2 Idempotency-Key header on checkout.
- N-3 Low-stock listing for admins (`/admin/inventory/low-stock?threshold=5`).
- N-4 Swagger UI with bearer auth.
- N-5 Testcontainers concurrency test proving no overselling.
- N-6 Docker Compose with the app + Postgres.

## 9. Out of Scope

Real payment gateway, email/SMS, refresh tokens, password reset, file/image upload, frontend, shipping/tax/discount engines, multi-warehouse inventory, production hardening (rate limiting, audit logging, etc.).

## 10. User Stories

**USER**
- US-1 As a user I can register and log in so I can shop.
- US-2 As a user I can view products of a category so I can find what I want.
- US-3 As a user I can add a product to my cart and change quantity so I control my purchase.
- US-4 As a user I can remove an item from my cart.
- US-5 As a user I can add a delivery address.
- US-6 As a user I can validate my cart and see exactly what is wrong before paying.
- US-7 As a user I can checkout and get an order confirmation if stock is available.
- US-8 As a user I get a clear error if stock is insufficient and my stock/cart is unchanged.
- US-9 As a user I can see my past orders.

**ADMIN**
- US-10 As an admin I can add and edit products.
- US-11 As an admin I can change price and stock.
- US-12 As an admin I can disable a product so it disappears from the storefront.
- US-13 As an admin I can assign a product to a category.

**SUPER_ADMIN**
- US-14 As a super admin I can promote a user to admin or demote them.
- US-15 As a super admin I can disable a user.
- US-16 As a super admin I can manage categories.
- US-17 As a super admin I can see all orders across all users.

## 11. Acceptance Criteria (key flows)

**AC-1 Checkout success**
Given a cart with product A (qty 2, stock 5) and a valid address, when USER calls `POST /orders/checkout`, then response is `201`, order status `PLACED`, stock of A becomes 3, cart becomes empty, order items contain price snapshots.

**AC-2 Checkout insufficient stock**
Given product A stock 1 and cart qty 3, checkout returns `409` with code `INSUFFICIENT_INVENTORY` listing `productId`, `requested`, `available`. No order is created, stock remains 1, cart still holds items.

**AC-3 Disabled product**
Given product B is disabled after being added to a cart, `POST /cart/validate` returns `valid=false` with issue `PRODUCT_DISABLED`; checkout returns `422`.

**AC-4 Authorization**
USER calling `POST /admin/products` → `403`. ADMIN calling `PATCH /super-admin/users/{id}/role` → `403`. No token → `401`.

**AC-5 Concurrency**
Two simultaneous checkouts for the last unit of a product: exactly one succeeds, the other gets `409`; stock ends at 0, never negative.

**AC-6 Payment failure rollback**
Checkout with `simulatePaymentFailure=true` returns `402`; no order persisted, inventory unchanged, cart intact.

**AC-7 Role management**
SUPER_ADMIN changes user X from USER to ADMIN; X's next request (new login) can call admin endpoints.

## 12. Success Metrics (for evaluation)

- 100% of listed endpoints work via Postman collection.
- All inventory rules INV-1 … INV-7 demonstrably hold (tests).
- ≥ 20 unit tests + ≥ 5 integration tests pass with `mvn test`.
- README lets a stranger run the project in < 10 minutes.
- No stack traces leak in API error responses.
