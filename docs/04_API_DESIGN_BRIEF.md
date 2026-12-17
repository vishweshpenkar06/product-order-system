# 04 — API Design & Developer-Experience Brief (the "UI/UX" document for a backend-only project)

> Since this assignment has no frontend, the "user interface" is the **API contract + Swagger + README + Postman collection**.
> This document defines the visual/consistency rules for those surfaces so everything feels uniform.

---

## 1. Design Principles

1. **Predictable:** same shapes, same naming, same status codes everywhere.
2. **Self-explanatory errors:** every error has a stable machine `code` and a human `message`.
3. **Minimal but complete:** no endpoint beyond the spec except the nice-to-haves listed in the PRD.
4. **Safe by default:** entities never exposed, passwords never returned, stack traces never leaked.
5. **Easy to review:** a reviewer should understand the project in 10 minutes from the README.

## 2. Naming Conventions

| Item | Convention | Example |
|------|-----------|---------|
| URL path | lowercase, plural nouns, kebab-case | `/api/v1/super-admin/users` |
| JSON fields | camelCase | `unitPrice`, `categoryId` |
| Enum values | UPPER_SNAKE_CASE | `SUPER_ADMIN`, `MOCK_CARD` |
| DB tables/columns | snake_case, plural tables | `cart_items.product_id` |
| Java classes | PascalCase with layer suffix | `CartServiceImpl` (optional) / `CartService` |
| DTOs | `XxxRequest`, `XxxResponse` | `AddCartItemRequest` |
| Branches | `feature/<short-name>` | `feature/checkout-flow` |
| Commits | Conventional Commits | `feat(cart): add cart validation endpoint` |

## 3. Response Shapes

### 3.1 Success — single resource (no envelope; plain DTO)

```json
{
  "id": 12,
  "name": "Wireless Mouse",
  "sku": "MOU-001",
  "price": 599.00,
  "categoryId": 3,
  "categoryName": "Electronics",
  "enabled": true,
  "availableQuantity": 25
}
```

### 3.2 Success — page

```json
{
  "content": [ { "...": "..." } ],
  "page": 0,
  "size": 10,
  "totalElements": 42,
  "totalPages": 5,
  "last": false
}
```

### 3.3 Error (always this shape)

```json
{
  "timestamp": "2026-12-17T10:15:30Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/v1/auth/register",
  "fieldErrors": [
    { "field": "email", "message": "must be a well-formed email address", "rejectedValue": "abc" }
  ],
  "details": []
}
```

### 3.4 Error code catalogue (`ErrorCode` enum)

`VALIDATION_FAILED, MALFORMED_REQUEST, UNAUTHORIZED, INVALID_CREDENTIALS, ACCOUNT_DISABLED, FORBIDDEN, RESOURCE_NOT_FOUND, DUPLICATE_RESOURCE, DATA_CONFLICT, INSUFFICIENT_INVENTORY, INVALID_CART, CART_EMPTY, PRODUCT_DISABLED, PAYMENT_FAILED, INVALID_OPERATION, CONCURRENT_MODIFICATION, INTERNAL_ERROR`

## 4. HTTP Status Policy

| Situation | Status |
|-----------|--------|
| Read OK / update OK | 200 |
| Created | 201 + `Location` |
| Deleted / cleared | 204 |
| Bad input / validation | 400 |
| Missing/invalid token | 401 |
| Wrong role | 403 |
| Not found (or not yours) | 404 |
| Conflict (duplicate, insufficient stock, invalid state) | 409 |
| Business-valid request but cart/state unprocessable | 422 |
| Payment failed | 402 |
| Unexpected | 500 |

## 5. Swagger / OpenAPI Requirements

- Title "ShopCore API", version `1.0.0`, short description with role legend.
- `bearerAuth` security scheme (HTTP bearer, JWT) so the **Authorize** button works.
- Controllers tagged: `Auth`, `Catalog`, `Cart`, `Addresses`, `Orders`, `Admin - Products`, `Super Admin - Users`, `Super Admin - Categories`, `Super Admin - Orders`.
- Each endpoint: `@Operation(summary=...)` and `@ApiResponse` for main error codes.
- Request DTO fields have `@Schema(example=...)`.

## 5.1 Postman Collection Requirements

- File `docs/postman/ShopCore.postman_collection.json` + environment `ShopCore.local.postman_environment.json`.
- Variables: `baseUrl`, `userToken`, `adminToken`, `superAdminToken`, `productId`, `categoryId`, `addressId`, `orderId`.
- Login requests have a test script saving the token to the right variable.
- Folder order mirrors the demo script (App Flow §12).

## 6. README Design (reviewer-first)

Sections in this exact order:

1. **Title + badges** (Java 17, Spring Boot 3, PostgreSQL) + one-paragraph summary.
2. **Features by role** (3 short lists).
3. **Tech stack**.
4. **Architecture** (layer diagram + package tree).
5. **Quick start** (prereqs, `docker compose up -d`, env vars, `./mvnw spring-boot:run`, URLs for Swagger).
6. **Default credentials** (seeded SUPER_ADMIN) with warning "demo only".
7. **Database schema** (ER diagram in Mermaid + table list + key constraints).
8. **Inventory & checkout design** (the algorithm + locking explanation, 10–15 lines).
9. **API list** (tables per role: method, path, role, description).
10. **Sample API requests** (curl, grouped by flow) + link to Postman collection.
11. **Error handling** (shape + codes).
12. **Testing** (how to run, what is covered).
13. **Design decisions & assumptions** (single role per user, mock payment, price snapshot, etc.).
14. **Possible improvements** (what you'd add for production).

Style: short sentences, tables for reference data, fenced code blocks with language tags, no emojis in headings, every command copy-pasteable.

## 7. Seed Data (for demo experience)

- Roles: USER, ADMIN, SUPER_ADMIN.
- SUPER_ADMIN: `superadmin@shopcore.com` / `SuperAdmin@123` (env-overridable).
- Optional dev seed users: `admin@shopcore.com / Admin@1234` (ADMIN), `user@shopcore.com / User@1234` (USER).
- Categories: Electronics, Books, Home & Kitchen, Fashion.
- ~12 sample products across categories, stock between 0 and 50, one disabled product, one with stock 1 (to demo insufficient stock), one with stock 0.
- Seed only in `dev` profile via `DataInitializer` (idempotent: check before insert).

## 8. Code-Style Rules

- Constructor injection only (`@RequiredArgsConstructor`), no field `@Autowired`.
- Methods ≤ ~30 lines; extract private helpers.
- Meaningful Javadoc on every service interface method and on the checkout algorithm.
- No magic numbers (constants for max qty = 100, default page size = 10).
- No `System.out.println`; use `log.info/warn/error`.
- No `Optional.get()` without check; use `orElseThrow(() -> new ResourceNotFoundException(...))`.
- All money uses `BigDecimal`; never `double`.
