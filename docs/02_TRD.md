# 02 — TRD: Technical Requirements Document

> Defines HOW it is built: stack, versions, architecture, packages, conventions, security, error handling, testing.
> The AI agent must NOT substitute technologies. If something is not listed here, choose the simplest option consistent with this document.

---

## 1. Technology Stack (fixed)

| Concern | Choice | Notes |
|---------|--------|-------|
| Language | Java 17 | LTS |
| Framework | Spring Boot 3.3.x | Jakarta namespace (`jakarta.*`) |
| Build | Maven (with wrapper `mvnw`) | |
| ORM | Spring Data JPA + Hibernate 6 | |
| Database | **PostgreSQL 16** (primary) | MySQL 8 compatibility notes in §14 |
| Migrations | Flyway | Hibernate `ddl-auto=validate` |
| Security | Spring Security 6 + JWT (jjwt 0.12.x) | Stateless, HS256 |
| Validation | Jakarta Bean Validation (`spring-boot-starter-validation`) | |
| Boilerplate | Lombok | `@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor`; avoid `@Data` on entities |
| Mapping | Hand-written mapper classes (`@Component`) | No MapStruct (keeps it explicit and easy to explain) |
| API docs | springdoc-openapi (`springdoc-openapi-starter-webmvc-ui` 2.x) | Swagger UI at `/swagger-ui.html` |
| Testing | JUnit 5, Mockito, Spring Boot Test, MockMvc, Testcontainers (PostgreSQL) | |
| Containerization | Docker Compose for Postgres (+ optional app container) | |
| Logging | SLF4J via Lombok `@Slf4j` | |

## 2. Architecture

### 2.1 Layered architecture

```
Client (Postman / Swagger)
        │  HTTP + JSON
        ▼
┌─────────────────────────┐
│ Controller layer        │  request mapping, @Valid, @PreAuthorize, returns DTOs
├─────────────────────────┤
│ Service layer           │  business rules, @Transactional, throws custom exceptions
├─────────────────────────┤
│ Repository layer        │  Spring Data JPA interfaces, custom queries, locks
├─────────────────────────┤
│ Entity / DB             │  JPA entities ↔ PostgreSQL
└─────────────────────────┘
Cross-cutting: security (JWT filter), exception handling (@RestControllerAdvice), mappers, config
```

**Rules**
1. Controllers never touch repositories or entities directly; they receive/return DTOs only.
2. Entities never leave the service layer (no entity in any controller signature or JSON response).
3. All business logic lives in services. Controllers contain no `if` business logic.
4. `@Transactional` on service methods (class-level `readOnly = true`, override on writes).
5. Repositories contain only data access.

### 2.2 Package structure

Base package: `com.shopcore`

```
com.shopcore
├── ShopCoreApplication.java
├── config/
│   ├── SecurityConfig.java          # filter chain, role hierarchy, method security
│   ├── OpenApiConfig.java
│   ├── DataInitializer.java         # seeds roles + SUPER_ADMIN (if absent)
│   └── JpaAuditingConfig.java
├── security/
│   ├── JwtService.java              # generate/validate token
│   ├── JwtAuthenticationFilter.java # OncePerRequestFilter
│   ├── CustomUserDetails.java
│   ├── CustomUserDetailsService.java
│   ├── RestAuthenticationEntryPoint.java   # 401 JSON
│   └── RestAccessDeniedHandler.java        # 403 JSON
├── controller/
│   ├── AuthController.java
│   ├── CategoryController.java            # public read
│   ├── ProductController.java             # public/user read
│   ├── CartController.java
│   ├── AddressController.java
│   ├── OrderController.java               # user: checkout + my orders
│   ├── AdminProductController.java
│   ├── SuperAdminUserController.java
│   ├── SuperAdminCategoryController.java
│   └── SuperAdminOrderController.java
├── service/
│   ├── AuthService.java
│   ├── UserService.java
│   ├── CategoryService.java
│   ├── ProductService.java
│   ├── InventoryService.java
│   ├── CartService.java
│   ├── CartValidationService.java
│   ├── AddressService.java
│   ├── OrderService.java
│   ├── CheckoutService.java
│   └── PaymentService.java                # simulated
├── repository/
│   ├── UserRepository.java
│   ├── RoleRepository.java
│   ├── CategoryRepository.java
│   ├── ProductRepository.java
│   ├── InventoryRepository.java
│   ├── CartRepository.java
│   ├── CartItemRepository.java
│   ├── AddressRepository.java
│   ├── OrderRepository.java
│   └── OrderItemRepository.java
├── entity/
│   ├── BaseEntity.java                    # createdAt, updatedAt (auditing)
│   ├── User.java  Role.java  Category.java  Product.java  Inventory.java
│   ├── Cart.java  CartItem.java  Address.java  Order.java  OrderItem.java
├── enums/
│   ├── RoleName.java          # USER, ADMIN, SUPER_ADMIN
│   ├── CartStatus.java        # ACTIVE, CHECKED_OUT
│   ├── OrderStatus.java       # PLACED, CANCELLED
│   ├── PaymentMethod.java     # COD, MOCK_CARD
│   ├── PaymentStatus.java     # PAID, PENDING, FAILED
│   └── CartIssueType.java     # PRODUCT_DISABLED, PRODUCT_NOT_FOUND, INSUFFICIENT_STOCK, PRICE_CHANGED, CART_EMPTY
├── dto/
│   ├── request/   (RegisterRequest, LoginRequest, CreateProductRequest, UpdateProductRequest,
│   │               UpdatePriceRequest, UpdateInventoryRequest, UpdateStatusRequest,
│   │               AssignCategoryRequest, CategoryRequest, AddCartItemRequest, UpdateCartItemRequest,
│   │               AddressRequest, CheckoutRequest, UpdateUserRoleRequest, UpdateUserStatusRequest)
│   └── response/  (AuthResponse, UserResponse, CategoryResponse, ProductResponse, AdminProductResponse,
│                   CartResponse, CartItemResponse, CartValidationResponse, CartIssue, AddressResponse,
│                   OrderResponse, OrderItemResponse, PageResponse<T>, ErrorResponse, FieldErrorDetail)
├── mapper/        (UserMapper, CategoryMapper, ProductMapper, CartMapper, AddressMapper, OrderMapper)
├── exception/
│   ├── ErrorCode.java                     # enum of machine-readable codes
│   ├── BaseApiException.java              # abstract, holds HttpStatus + ErrorCode
│   ├── ResourceNotFoundException.java     # 404
│   ├── DuplicateResourceException.java    # 409
│   ├── InsufficientInventoryException.java# 409 (carries list of shortages)
│   ├── InvalidCartException.java          # 422 (carries list of CartIssue)
│   ├── EmptyCartException.java            # 422
│   ├── ProductDisabledException.java      # 422
│   ├── PaymentFailedException.java        # 402
│   ├── InvalidOperationException.java     # 400/409 business rule violated
│   ├── AccessDeniedBusinessException.java # 403 (e.g., accessing someone else's address/order)
│   └── GlobalExceptionHandler.java        # @RestControllerAdvice
└── util/ (OrderNumberGenerator, SecurityUtils)
```

## 3. Configuration

`application.yml` (profiles: default = dev, `test`):

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/shopcore}
    username: ${DB_USERNAME:shopcore}
    password: ${DB_PASSWORD:shopcore}
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
    properties:
      hibernate:
        jdbc.time_zone: UTC
        format_sql: true
  flyway:
    enabled: true
    locations: classpath:db/migration
app:
  jwt:
    secret: ${JWT_SECRET:change-me-change-me-change-me-change-me-32bytes+}
    expiration-minutes: ${JWT_EXPIRATION_MINUTES:120}
  seed:
    super-admin-email: ${SUPER_ADMIN_EMAIL:superadmin@shopcore.com}
    super-admin-password: ${SUPER_ADMIN_PASSWORD:SuperAdmin@123}
server:
  port: 8080
```

- `open-in-view: false` is mandatory (prevents lazy loading in controllers).
- Never commit real secrets; `.env.example` documents variables.

## 4. Security Design

- **Stateless JWT** in `Authorization: Bearer <token>`.
- Claims: `sub` = userId, `email`, `role` (e.g. `SUPER_ADMIN`), `iat`, `exp`.
- `JwtAuthenticationFilter` validates the token, then **loads the user from DB** to confirm the account is still enabled (so disabling/role changes take effect on the next request, not after token expiry).
- Authorities: `ROLE_USER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`.
- `RoleHierarchy` bean: `ROLE_SUPER_ADMIN > ROLE_ADMIN > ROLE_USER`.
- `@EnableMethodSecurity`; controllers use `@PreAuthorize("hasRole('ADMIN')")` etc. URL-level rules in the filter chain as a second line of defence:

| Pattern | Access |
|---------|--------|
| `POST /api/v1/auth/register`, `POST /api/v1/auth/login` | public |
| `GET /api/v1/categories/**`, `GET /api/v1/products/**` | public (but returns only enabled products unless caller is ADMIN+ using admin endpoints) |
| `/swagger-ui/**`, `/v3/api-docs/**`, `/actuator/health` | public |
| `/api/v1/admin/**` | `hasRole('ADMIN')` (SUPER_ADMIN inherits) |
| `/api/v1/super-admin/**` | `hasRole('SUPER_ADMIN')` |
| everything else under `/api/v1/**` | authenticated |

- Passwords hashed with `BCryptPasswordEncoder`.
- 401 and 403 responses use the same JSON `ErrorResponse` shape.
- CSRF disabled (stateless API). CORS: allow all origins in dev config.
- Ownership checks are done in services: a user can only read/modify **their own** cart, addresses, orders. Violations → `404` (preferred, avoids leaking existence) or `403`.

## 5. Concurrency & Inventory Strategy (critical)

- `inventory` has one row per product (`product_id` unique), `quantity >= 0` (CHECK), and `version` (`@Version`).
- Checkout locks the needed inventory rows with **pessimistic write lock**:
  ```java
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select i from Inventory i where i.product.id in :ids order by i.product.id")
  List<Inventory> findAllByProductIdsForUpdate(@Param("ids") Collection<Long> ids);
  ```
- **Always lock in ascending product id order** → avoids deadlocks between concurrent checkouts.
- Checkout is a **single transaction**: validate → lock → check stock → create order + items → decrement stock → mark cart CHECKED_OUT/clear items → commit. Any exception rolls back everything.
- Admin inventory update uses the same lock so admin edits and checkouts serialize correctly.
- `@Version` on `Inventory` is a safety net (optimistic) in addition to the pessimistic lock.

## 6. Checkout Algorithm (authoritative)

```
checkout(userId, CheckoutRequest{addressId, paymentMethod, simulatePaymentFailure}):
  @Transactional
  1. address = addressRepo.findByIdAndUserId(addressId, userId) or 404
  2. cart = cartRepo.findActiveByUserId(userId) or EmptyCartException
  3. if cart has no items → EmptyCartException (422, CART_EMPTY)
  4. validation = cartValidationService.validate(cart)           # MANDATORY step (INV-3)
       checks: product exists, product.enabled, price drift flag (informational)
     if any blocking issue (PRODUCT_DISABLED / PRODUCT_NOT_FOUND) → InvalidCartException(422, issues)
  5. productIds = sorted ids of cart items
     inventories = inventoryRepo.findAllByProductIdsForUpdate(productIds)   # row locks
  6. shortages = items where inventory.quantity < item.quantity
     if not empty → InsufficientInventoryException(409, shortages)
  7. build Order(status=PLACED, paymentMethod, paymentStatus=PENDING, address snapshot, orderNumber)
     for each cart item → OrderItem(productId, productName, sku, unitPrice=current product price, quantity, lineTotal)
     order.totalAmount = sum(lineTotal)
  8. paymentService.pay(order, method, simulateFailure)
       failure → PaymentFailedException(402)  → whole transaction rolls back
       success → paymentStatus = PAID  (COD → paymentStatus = PENDING, still allowed)
  9. for each inventory: quantity -= item.quantity      # INV-1 — only now
  10. orderRepo.save(order); cart.status = CHECKED_OUT (or delete items); new empty cart lazily next time
  11. return OrderResponse
```

`PRICE_CHANGED` is **non-blocking**: the order uses the current price; the validate endpoint reports it as a warning so the UI could ask the user to confirm.

## 7. Validation Requirements

Use Jakarta annotations on request DTOs. Minimum set:

| DTO | Rules |
|-----|-------|
| RegisterRequest | `@NotBlank @Size(2..100) name`; `@NotBlank @Email email`; `@NotBlank @Size(min=8,max=64)` password with `@Pattern` (≥1 letter and ≥1 digit); optional `@Pattern` phone |
| LoginRequest | `@NotBlank @Email email`, `@NotBlank password` |
| CreateProductRequest | `@NotBlank @Size(max=150) name`; `@Size(max=2000) description`; `@NotBlank @Size(max=50) sku`; `@NotNull @DecimalMin("0.01") @Digits(10,2) price`; `@NotNull categoryId`; `@NotNull @PositiveOrZero initialStock`; `enabled` default true |
| UpdatePriceRequest | `@NotNull @DecimalMin("0.01") @Digits(10,2) price` |
| UpdateInventoryRequest | `@NotNull mode` (`SET`/`ADJUST`), `@NotNull Integer quantity` (SET ≥ 0; ADJUST may be negative; result must be ≥ 0, validated in service) |
| AddCartItemRequest | `@NotNull productId`; `@NotNull @Min(1) @Max(100) quantity` |
| UpdateCartItemRequest | `@NotNull @Min(1) @Max(100) quantity` |
| AddressRequest | `@NotBlank fullName, line1, city, state`; `@NotBlank @Pattern(\d{4,10}) postalCode`; `@NotBlank country`; `@NotBlank @Pattern phone`; `line2` optional |
| CheckoutRequest | `@NotNull addressId`; `@NotNull paymentMethod`; `simulatePaymentFailure` optional boolean |
| CategoryRequest | `@NotBlank @Size(max=100) name`; `@Size(max=500) description` |
| UpdateUserRoleRequest | `@NotNull role` |
| Path/query | `@Positive` ids; `page >= 0`, `1 <= size <= 100` |

## 8. Exception Handling Requirements

`GlobalExceptionHandler` (`@RestControllerAdvice`) maps:

| Exception | HTTP | `code` |
|-----------|------|--------|
| `MethodArgumentNotValidException`, `ConstraintViolationException` | 400 | `VALIDATION_FAILED` (with `fieldErrors[]`) |
| `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | 400 | `MALFORMED_REQUEST` |
| `AuthenticationException` / bad credentials | 401 | `UNAUTHORIZED` / `INVALID_CREDENTIALS` |
| `AccessDeniedException` | 403 | `FORBIDDEN` |
| `ResourceNotFoundException` | 404 | `RESOURCE_NOT_FOUND` |
| `DuplicateResourceException`, `DataIntegrityViolationException` | 409 | `DUPLICATE_RESOURCE` / `DATA_CONFLICT` |
| `InsufficientInventoryException` | 409 | `INSUFFICIENT_INVENTORY` |
| `InvalidOperationException` | 409 (or 400) | `INVALID_OPERATION` |
| `InvalidCartException`, `EmptyCartException`, `ProductDisabledException` | 422 | `INVALID_CART`, `CART_EMPTY`, `PRODUCT_DISABLED` |
| `PaymentFailedException` | 402 | `PAYMENT_FAILED` |
| `OptimisticLockingFailureException` | 409 | `CONCURRENT_MODIFICATION` |
| `Exception` (fallback) | 500 | `INTERNAL_ERROR` (generic message; log stack trace server-side only) |

**ErrorResponse shape**

```json
{
  "timestamp": "2026-12-17T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "code": "INSUFFICIENT_INVENTORY",
  "message": "Insufficient inventory for 1 product(s)",
  "path": "/api/v1/orders/checkout",
  "fieldErrors": [],
  "details": [ { "productId": 12, "productName": "Mouse", "requested": 3, "available": 1 } ]
}
```

## 9. API Conventions

- Base path `/api/v1`. JSON only. `camelCase` fields. ISO-8601 UTC timestamps (`Instant`).
- Money as `BigDecimal` serialized as number with 2 decimals; stored `NUMERIC(12,2)`.
- Pagination via `page`, `size`, `sort` (e.g. `sort=price,asc`); response wrapped in `PageResponse<T>`: `content, page, size, totalElements, totalPages, last`.
- Status codes: `200` OK, `201` Created (+ `Location` header), `204` No Content for deletes, errors as §8.
- Whitelist sortable fields (`name`, `price`, `createdAt`) to prevent invalid sort property errors.

## 10. JPA / Hibernate Guidelines

- Entities: `@Entity`, explicit `@Table(name=...)`, `@Id @GeneratedValue(strategy = IDENTITY)` (`BIGINT`).
- Relationships `LAZY` by default; fetch what's needed with `@EntityGraph` / `join fetch` to avoid N+1 (cart items with product, order items).
- `equals/hashCode` based on id (or business key), not on all fields.
- `Inventory` ↔ `Product`: `@OneToOne(fetch = LAZY)` owned by `inventory.product_id`.
- Use `Instant` for timestamps with `@CreatedDate/@LastModifiedDate`.
- Enums stored as `STRING`.
- Do not use `CascadeType.REMOVE` on anything that would delete orders.

## 11. Testing Requirements

| Level | What |
|-------|------|
| Unit (Mockito) | `CartService` (add merges qty, disabled product rejected), `CartValidationService` (each issue type), `CheckoutService` (success, insufficient stock, empty cart, payment failure rolls back), `InventoryService` (SET/ADJUST, never negative), `UserService` (role rules BR-8) |
| Web slice (`@WebMvcTest`/MockMvc) | validation errors → 400 shape; 401/403 mapping |
| Integration (`@SpringBootTest` + Testcontainers Postgres) | full flow register→login→browse→cart→address→checkout; RBAC matrix; concurrent checkout of last unit (ExecutorService, 2–5 threads) |
| Naming | `methodUnderTest_condition_expectedResult` |

Minimum: **20 unit + 5 integration tests**, all green with `./mvnw test`.

## 12. Non-Functional Requirements (lightweight)

- App starts with `docker compose up -d` + `./mvnw spring-boot:run` and no manual DB steps (Flyway creates schema + seeds roles/categories/sample products via a `dev` seed migration or `DataInitializer`).
- No stack traces or SQL in API responses.
- Passwords never logged or returned.
- Response time targets irrelevant; correctness first.

## 13. Dependencies (pom.xml)

`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `flyway-core` + `flyway-database-postgresql`, `postgresql` (runtime), `jjwt-api/impl/jackson` 0.12.x, `springdoc-openapi-starter-webmvc-ui`, `lombok` (optional), `spring-boot-starter-actuator`; test: `spring-boot-starter-test`, `spring-security-test`, `testcontainers` `junit-jupiter` + `postgresql`, `spring-boot-testcontainers`.

## 14. MySQL Compatibility Note

Primary target is PostgreSQL. If MySQL is required: change driver/URL, use `flyway-mysql`, replace `BIGSERIAL`/`TIMESTAMPTZ` with `BIGINT AUTO_INCREMENT`/`DATETIME(6)`, keep `CHECK` constraints (MySQL 8.0.16+), and keep `PESSIMISTIC_WRITE` (works via `SELECT ... FOR UPDATE`, InnoDB). Provide this as a README section only; do not implement both.
