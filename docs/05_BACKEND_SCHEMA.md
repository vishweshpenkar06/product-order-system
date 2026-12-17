# 05 — Backend Schema: Database, Entities, Auth & Security Rules

> Authoritative DB design. Flyway migration `V1__init_schema.sql` must match this file. JPA entities must match the migration (Hibernate runs in `validate` mode).

---

## 1. ER Diagram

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

## 2. Tables Overview

| Table | Purpose |
|-------|---------|
| `roles` | USER / ADMIN / SUPER_ADMIN |
| `users` | Accounts (one role each) |
| `categories` | Product categories |
| `products` | Catalog items (enabled flag, price, category) |
| `inventory` | Stock per product (1:1) |
| `cart` | One ACTIVE cart per user |
| `cart_items` | Lines in a cart |
| `addresses` | Saved user addresses |
| `orders` | Placed orders (header, payment, address snapshot) |
| `order_items` | Order lines with price/name snapshots |

> Spec table names are `cart` (singular) and `cart_items`. Use exactly `cart`, `cart_items`, `orders`, `order_items`, `addresses`, `inventory`, `users`, `roles`, `products`, `categories`.

## 3. DDL (PostgreSQL) — `src/main/resources/db/migration/V1__init_schema.sql`

```sql
CREATE TABLE roles (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(30)  NOT NULL UNIQUE,
    description VARCHAR(200),
    CONSTRAINT chk_roles_name CHECK (name IN ('USER','ADMIN','SUPER_ADMIN'))
);

CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100)  NOT NULL,
    email       VARCHAR(150)  NOT NULL,
    password    VARCHAR(100)  NOT NULL,           -- BCrypt hash
    phone       VARCHAR(20),
    role_id     BIGINT        NOT NULL REFERENCES roles(id),
    enabled     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));
CREATE INDEX idx_users_role ON users(role_id);

CREATE TABLE categories (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE products (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(150)   NOT NULL,
    description VARCHAR(2000),
    sku         VARCHAR(50)    NOT NULL UNIQUE,
    price       NUMERIC(12,2)  NOT NULL,
    category_id BIGINT         NOT NULL REFERENCES categories(id),
    enabled     BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT chk_products_price CHECK (price > 0)
);
CREATE INDEX idx_products_category ON products(category_id);
CREATE INDEX idx_products_enabled  ON products(enabled);
CREATE INDEX idx_products_name_lower ON products (LOWER(name));

CREATE TABLE inventory (
    id          BIGSERIAL PRIMARY KEY,
    product_id  BIGINT      NOT NULL UNIQUE REFERENCES products(id),
    quantity    INTEGER     NOT NULL DEFAULT 0,
    version     BIGINT      NOT NULL DEFAULT 0,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_inventory_qty CHECK (quantity >= 0)       -- INV-4
);

CREATE TABLE cart (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users(id),
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_cart_status CHECK (status IN ('ACTIVE','CHECKED_OUT'))
);
-- only one ACTIVE cart per user
CREATE UNIQUE INDEX uq_cart_one_active_per_user ON cart(user_id) WHERE status = 'ACTIVE';

CREATE TABLE cart_items (
    id          BIGSERIAL PRIMARY KEY,
    cart_id     BIGINT      NOT NULL REFERENCES cart(id) ON DELETE CASCADE,
    product_id  BIGINT      NOT NULL REFERENCES products(id),
    quantity    INTEGER     NOT NULL,
    price_at_add NUMERIC(12,2) NOT NULL,                      -- used to detect PRICE_CHANGED
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_cart_item_product UNIQUE (cart_id, product_id),
    CONSTRAINT chk_cart_item_qty CHECK (quantity BETWEEN 1 AND 100)
);

CREATE TABLE addresses (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    full_name   VARCHAR(100) NOT NULL,
    line1       VARCHAR(200) NOT NULL,
    line2       VARCHAR(200),
    city        VARCHAR(100) NOT NULL,
    state       VARCHAR(100) NOT NULL,
    postal_code VARCHAR(10)  NOT NULL,
    country     VARCHAR(100) NOT NULL,
    phone       VARCHAR(20)  NOT NULL,
    is_default  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_addresses_user ON addresses(user_id);

CREATE TABLE orders (
    id               BIGSERIAL PRIMARY KEY,
    order_number     VARCHAR(30)   NOT NULL UNIQUE,
    user_id          BIGINT        NOT NULL REFERENCES users(id),
    status           VARCHAR(20)   NOT NULL,
    payment_method   VARCHAR(20)   NOT NULL,
    payment_status   VARCHAR(20)   NOT NULL,
    total_amount     NUMERIC(12,2) NOT NULL,
    shipping_address TEXT          NOT NULL,               -- snapshot (formatted text or JSON)
    placed_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_orders_status  CHECK (status IN ('PLACED','CANCELLED')),
    CONSTRAINT chk_orders_pm      CHECK (payment_method IN ('COD','MOCK_CARD')),
    CONSTRAINT chk_orders_ps      CHECK (payment_status IN ('PENDING','PAID','FAILED')),
    CONSTRAINT chk_orders_total   CHECK (total_amount >= 0)
);
CREATE INDEX idx_orders_user   ON orders(user_id);
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_orders_placed ON orders(placed_at DESC);

CREATE TABLE order_items (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT        NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id   BIGINT        NOT NULL REFERENCES products(id),
    product_name VARCHAR(150)  NOT NULL,                  -- snapshot
    sku          VARCHAR(50)   NOT NULL,                  -- snapshot
    unit_price   NUMERIC(12,2) NOT NULL,                  -- snapshot
    quantity     INTEGER       NOT NULL,
    line_total   NUMERIC(12,2) NOT NULL,
    CONSTRAINT chk_oi_qty   CHECK (quantity > 0),
    CONSTRAINT chk_oi_price CHECK (unit_price > 0)
);
CREATE INDEX idx_order_items_order ON order_items(order_id);

-- seed roles (always)
INSERT INTO roles(name, description) VALUES
  ('USER','Shopper'),
  ('ADMIN','Catalog and inventory manager'),
  ('SUPER_ADMIN','System owner');
```

The SUPER_ADMIN user is created by `DataInitializer` (needs a BCrypt hash from `PasswordEncoder`, so it cannot live in plain SQL).

## 4. Entity Specifications

Common: `BaseEntity` (`@MappedSuperclass`, `@EntityListeners(AuditingEntityListener.class)`) with `createdAt`, `updatedAt` as `Instant`.

| Entity | Table | Key fields & mappings |
|--------|-------|----------------------|
| `Role` | roles | `id`, `@Enumerated(STRING) RoleName name` |
| `User` | users | `name, email, password, phone, enabled`; `@ManyToOne(LAZY) Role role` |
| `Category` | categories | `name, description`; `@OneToMany(mappedBy="category") products` (not cascaded) |
| `Product` | products | `name, description, sku, price, enabled`; `@ManyToOne(LAZY) Category`; `@OneToOne(mappedBy="product", LAZY) Inventory` |
| `Inventory` | inventory | `@OneToOne(LAZY) @JoinColumn(product_id) Product`; `int quantity`; `@Version Long version` |
| `Cart` | cart | `@ManyToOne(LAZY) User`; `@Enumerated(STRING) CartStatus status`; `@OneToMany(mappedBy="cart", cascade=ALL, orphanRemoval=true) List<CartItem> items` |
| `CartItem` | cart_items | `@ManyToOne(LAZY) Cart`; `@ManyToOne(LAZY) Product`; `quantity`; `priceAtAdd` |
| `Address` | addresses | `@ManyToOne(LAZY) User` + address fields + `isDefault` |
| `Order` | orders | `orderNumber, status, paymentMethod, paymentStatus, totalAmount, shippingAddress, placedAt`; `@ManyToOne(LAZY) User`; `@OneToMany(mappedBy="order", cascade=ALL) List<OrderItem> items` |
| `OrderItem` | order_items | `@ManyToOne(LAZY) Order`; `@ManyToOne(LAZY) Product`; `productName, sku, unitPrice, quantity, lineTotal` |

## 5. Key Repository Queries

```java
// UserRepository
Optional<User> findByEmailIgnoreCase(String email);
boolean existsByEmailIgnoreCase(String email);
long countByRole_Name(RoleName name);
Page<User> search(...)  // JPQL with optional role/enabled/q filters

// ProductRepository
@Query("select p from Product p where (:enabledOnly = false or p.enabled = true)
        and (:categoryId is null or p.category.id = :categoryId)
        and (:q is null or lower(p.name) like lower(concat('%', :q, '%')))")
Page<Product> search(Boolean enabledOnly, Long categoryId, String q, Pageable pageable);
boolean existsBySkuIgnoreCase(String sku);

// CategoryRepository
boolean existsByNameIgnoreCase(String name);
// ProductRepository
long countByCategoryId(Long categoryId);

// InventoryRepository
Optional<Inventory> findByProductId(Long productId);
@Lock(PESSIMISTIC_WRITE) List<Inventory> findAllByProductIdsForUpdate(Collection<Long> ids);  // ORDER BY product id
@Lock(PESSIMISTIC_WRITE) Optional<Inventory> findForUpdateByProductId(Long productId);

// CartRepository
@EntityGraph(attributePaths = {"items","items.product","items.product.inventory"})
Optional<Cart> findByUser_IdAndStatus(Long userId, CartStatus status);

// AddressRepository
List<Address> findByUser_IdOrderByIsDefaultDescIdAsc(Long userId);
Optional<Address> findByIdAndUser_Id(Long id, Long userId);

// OrderRepository
Page<Order> findByUser_Id(Long userId, Pageable pageable);
Optional<Order> findByIdAndUser_Id(Long id, Long userId);
Page<Order> searchAll(Long userId, OrderStatus status, Instant from, Instant to, Pageable pageable);
```

## 6. Authentication & Authorization Model

- One role per user (`users.role_id`). Hierarchy enforced by `RoleHierarchy`, not by duplicating rows.
- Registration → role `USER` only. Elevation only via `PATCH /super-admin/users/{id}/role`.
- JWT claims: `sub`, `email`, `role`. The DB is the source of truth on each request (enabled/role are re-read).
- Seeded SUPER_ADMIN from `app.seed.*` properties.

## 7. Data Integrity & Security Rules

| Rule | Enforced by |
|------|-------------|
| Email unique, case-insensitive | unique index on `LOWER(email)` + service check |
| SKU unique | unique constraint + service check |
| Stock ≥ 0 | CHECK + service check + lock |
| Price > 0 | CHECK + `@DecimalMin` |
| One active cart per user | partial unique index |
| One cart line per product | unique `(cart_id, product_id)`; service merges quantities |
| Order history preserved | no hard delete of products/users; order_items snapshot; no cascade from product |
| Ownership | services filter by `userId` from `SecurityContext`, never from request body |
| Category delete protection | `countByCategoryId > 0` → 409 + FK |
| No overselling | pessimistic lock in checkout, ordered by product id |

## 8. Transaction Boundaries

| Operation | Transaction scope |
|-----------|-------------------|
| Create product | Product + Inventory row (atomic) |
| Adjust inventory | lock row → validate → update |
| Add/update/remove cart item | single tx |
| Checkout | whole algorithm in one tx (see TRD §6) |
| Role change | single tx with last-super-admin check |

## 9. Sample Reference Queries (for README)

```sql
-- stock per product
SELECT p.id, p.name, i.quantity FROM products p JOIN inventory i ON i.product_id = p.id;
-- orders with items for a user
SELECT o.order_number, o.total_amount, oi.product_name, oi.quantity
FROM orders o JOIN order_items oi ON oi.order_id = o.id WHERE o.user_id = 2;
```
