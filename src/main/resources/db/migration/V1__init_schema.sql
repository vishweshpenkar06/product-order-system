-- ShopCore schema (source: docs/05_BACKEND_SCHEMA.md section 3, verbatim).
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
    password    VARCHAR(100)  NOT NULL,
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
    CONSTRAINT chk_inventory_qty CHECK (quantity >= 0)
);

CREATE TABLE cart (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT      NOT NULL REFERENCES users(id),
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_cart_status CHECK (status IN ('ACTIVE','CHECKED_OUT'))
);
CREATE UNIQUE INDEX uq_cart_one_active_per_user ON cart(user_id) WHERE status = 'ACTIVE';

CREATE TABLE cart_items (
    id          BIGSERIAL PRIMARY KEY,
    cart_id     BIGINT      NOT NULL REFERENCES cart(id) ON DELETE CASCADE,
    product_id  BIGINT      NOT NULL REFERENCES products(id),
    quantity    INTEGER     NOT NULL,
    price_at_add NUMERIC(12,2) NOT NULL,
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
    shipping_address TEXT          NOT NULL,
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
    product_name VARCHAR(150)  NOT NULL,
    sku          VARCHAR(50)   NOT NULL,
    unit_price   NUMERIC(12,2) NOT NULL,
    quantity     INTEGER       NOT NULL,
    line_total   NUMERIC(12,2) NOT NULL,
    CONSTRAINT chk_oi_qty   CHECK (quantity > 0),
    CONSTRAINT chk_oi_price CHECK (unit_price > 0)
);
CREATE INDEX idx_order_items_order ON order_items(order_id);

INSERT INTO roles(name, description) VALUES
  ('USER','Shopper'),
  ('ADMIN','Catalog and inventory manager'),
  ('SUPER_ADMIN','System owner');
