# 03 — App Flow: API Navigation & Request Journeys

> There is no UI, so "navigation" = the order in which API calls are made by each role, and the full request lifecycle inside the backend.
> Use this to understand how endpoints connect, what each call requires, and what each failure looks like.

---

## 1. Master Journey Map

```
              ┌──────────────┐
              │  Anonymous   │
              └──────┬───────┘
     register / login│        browse categories & products (public)
                     ▼
              ┌──────────────┐
              │  USER (JWT)  │
              └──────┬───────┘
  addresses ◄────────┤────────► cart (add/update/remove/view)
                     │                 │
                     │          POST /cart/validate
                     │                 │ valid?
                     ▼                 ▼
               POST /orders/checkout ──► ORDER PLACED ──► GET /orders, /orders/{id}
                     │ fails: 409 stock / 422 cart / 402 payment (no side effects)
                     ▼
              ┌──────────────┐        ┌────────────────────┐
              │ ADMIN (JWT)  │        │ SUPER_ADMIN (JWT)  │
              │ products,    │        │ users, roles,      │
              │ price, stock │        │ categories,        │
              │ enable/disable│       │ all orders         │
              └──────────────┘        └────────────────────┘
```

## 2. Role-Based Endpoint Access Matrix

Legend: ✅ allowed, ❌ 403, 🔓 public, 🔑 401 if no token

| Endpoint | Anonymous | USER | ADMIN | SUPER_ADMIN |
|----------|:---------:|:----:|:-----:|:-----------:|
| `POST /auth/register`, `POST /auth/login` | 🔓 | ✅ | ✅ | ✅ |
| `GET /auth/me` | 🔑 | ✅ | ✅ | ✅ |
| `GET /categories`, `GET /categories/{id}` | 🔓 | ✅ | ✅ | ✅ |
| `GET /products`, `GET /products/{id}` (enabled only) | 🔓 | ✅ | ✅ | ✅ |
| `/cart/**` | 🔑 | ✅ | ✅ | ✅ |
| `/addresses/**` | 🔑 | ✅ | ✅ | ✅ |
| `POST /orders/checkout`, `GET /orders`, `GET /orders/{id}` (own) | 🔑 | ✅ | ✅ | ✅ |
| `/admin/products/**` | 🔑 | ❌ | ✅ | ✅ |
| `/super-admin/users/**` | 🔑 | ❌ | ❌ | ✅ |
| `/super-admin/categories/**` | 🔑 | ❌ | ❌ | ✅ |
| `/super-admin/orders/**` | 🔑 | ❌ | ❌ | ✅ |

## 3. Journey A — Registration & Login

```
Client → POST /api/v1/auth/register {name,email,password}
  Controller: @Valid → 400 VALIDATION_FAILED on bad input
  AuthService: email exists? → 409 DUPLICATE_RESOURCE
              encode password, role = USER, enabled = true, save
  ← 201 UserResponse

Client → POST /api/v1/auth/login {email,password}
  AuthService: authenticate via AuthenticationManager
     bad credentials → 401 INVALID_CREDENTIALS
     user disabled   → 401/403 ACCOUNT_DISABLED
  JwtService.generate(user)
  ← 200 { accessToken, tokenType:"Bearer", expiresInSeconds, user:{id,name,email,role} }

Every later call → Header: Authorization: Bearer <accessToken>
```

**Per-request security pipeline**

```
Request → JwtAuthenticationFilter
   no header → continue anonymous (public endpoints OK, protected → 401 via EntryPoint)
   token invalid/expired → 401 UNAUTHORIZED
   token ok → load user by id → disabled? → 401 → set SecurityContext with ROLE_x
→ URL rules → @PreAuthorize → Controller
   insufficient role → 403 FORBIDDEN (AccessDeniedHandler)
```

## 4. Journey B — Browse Products (USER)

```
GET /api/v1/categories                         → list of categories (id, name)
GET /api/v1/products?categoryId=3&q=mouse&page=0&size=10&sort=price,asc
   ProductService.search(filters) → only enabled=true products (+ category enabled)
   ← 200 PageResponse<ProductResponse{id,name,description,sku,price,categoryId,categoryName,inStock,availableQuantity}>
GET /api/v1/products/{id}
   not found OR disabled → 404 RESOURCE_NOT_FOUND
```

`availableQuantity` is informational (read from inventory); it is **not** a reservation.

## 5. Journey C — Cart Management

State: each user has at most one `ACTIVE` cart, created lazily on first access.

```
GET /api/v1/cart
   ← CartResponse{ cartId, items:[{itemId, productId, name, unitPrice, quantity, lineTotal, available, enabled}], subtotal, totalItems }

POST /api/v1/cart/items {productId, quantity}
   product missing → 404; product disabled → 422 PRODUCT_DISABLED
   item already in cart → quantity = existing + requested (merge); cap 100
   (stock is NOT reduced; a soft check may reject if requested > available → 409 INSUFFICIENT_INVENTORY — optional, recommended)
   ← 200 CartResponse

PUT /api/v1/cart/items/{itemId} {quantity}
   item not in caller's cart → 404
   ← 200 CartResponse

DELETE /api/v1/cart/items/{itemId}   ← 200 CartResponse (or 204)
DELETE /api/v1/cart                  ← 204 (clears all items)
```

## 6. Journey D — Address Management

```
POST   /api/v1/addresses        {fullName,line1,line2?,city,state,postalCode,country,phone,isDefault?}  ← 201 AddressResponse
GET    /api/v1/addresses        ← list (caller's only)
PUT    /api/v1/addresses/{id}   ← 200 (404 if not caller's)
DELETE /api/v1/addresses/{id}   ← 204 (404 if not caller's)
```
Setting `isDefault=true` unsets the previous default in the same transaction. First address is default automatically.
Deleting an address used by past orders is allowed (orders hold a text snapshot).

## 7. Journey E — Cart Validation → Checkout (core flow)

```
Step 1 (recommended before paying): POST /api/v1/cart/validate
   ← 200 CartValidationResponse
   {
     "valid": false,
     "issues": [
       {"type":"INSUFFICIENT_STOCK","productId":12,"productName":"Mouse","requested":3,"available":1,"blocking":true},
       {"type":"PRODUCT_DISABLED","productId":15,"productName":"Cable","blocking":true},
       {"type":"PRICE_CHANGED","productId":9,"oldPrice":499.00,"newPrice":549.00,"blocking":false}
     ],
     "subtotal": 1234.00
   }
   valid = (no blocking issues). Empty cart → valid=false, issue CART_EMPTY.

Step 2: POST /api/v1/orders/checkout {addressId, paymentMethod, simulatePaymentFailure?}
   (validation runs AGAIN inside; client cannot bypass)
```

### Checkout sequence (inside one DB transaction)

```
OrderController → CheckoutService.checkout()
  ├─ load address (must belong to caller)          ✗ 404
  ├─ load ACTIVE cart with items                   ✗ 422 CART_EMPTY
  ├─ CartValidationService.validate(cart)          ✗ 422 INVALID_CART (disabled / not found)
  ├─ lock inventory rows (ORDER BY product_id)     
  ├─ compare qty vs stock                          ✗ 409 INSUFFICIENT_INVENTORY (lists all shortages)
  ├─ build Order + OrderItems (price snapshots)
  ├─ PaymentService.pay()                          ✗ 402 PAYMENT_FAILED → ROLLBACK ALL
  ├─ inventory.quantity -= qty                     (only reached on success)
  ├─ save order; cart → CHECKED_OUT
  └─ COMMIT → 201 OrderResponse
```

**Outcome table**

| Situation | HTTP | Code | Stock changed? | Order created? | Cart kept? |
|-----------|------|------|:--:|:--:|:--:|
| Success | 201 | — | yes | yes | emptied |
| Empty cart | 422 | CART_EMPTY | no | no | — |
| Disabled/missing product in cart | 422 | INVALID_CART | no | no | yes |
| Insufficient stock | 409 | INSUFFICIENT_INVENTORY | no | no | yes |
| Payment failure | 402 | PAYMENT_FAILED | no | no | yes |
| Address not yours / missing | 404 | RESOURCE_NOT_FOUND | no | no | yes |
| Bad body | 400 | VALIDATION_FAILED | no | no | yes |

## 8. Journey F — View Orders

```
GET /api/v1/orders?page=0&size=10            ← caller's orders, newest first
GET /api/v1/orders/{id}                      ← 404 if not caller's
OrderResponse{ id, orderNumber, status, paymentMethod, paymentStatus, totalAmount,
               shippingAddress{...snapshot...}, items:[{productId,productName,sku,unitPrice,quantity,lineTotal}], placedAt }
```

## 9. Journey G — ADMIN: Product & Inventory Management

```
GET   /api/v1/admin/products?status=ALL|ENABLED|DISABLED&categoryId=&q=&page=   ← includes disabled + stock
POST  /api/v1/admin/products {name,description,sku,price,categoryId,initialStock,enabled}
        category missing → 404; duplicate sku → 409; creates Product + Inventory row in one transaction ← 201
PUT   /api/v1/admin/products/{id}  {name,description,sku}                         ← update details
PATCH /api/v1/admin/products/{id}/price      {price}
PATCH /api/v1/admin/products/{id}/inventory  {mode:"SET"|"ADJUST", quantity}
        result < 0 → 409 INVALID_OPERATION ("inventory cannot be negative")
PATCH /api/v1/admin/products/{id}/status     {enabled:true|false}
PATCH /api/v1/admin/products/{id}/category   {categoryId}
```
Effects on carts: disabling a product does not delete cart lines; they are flagged by validation.

## 10. Journey H — SUPER_ADMIN

```
GET   /api/v1/super-admin/users?role=&enabled=&q=&page=
GET   /api/v1/super-admin/users/{id}
PATCH /api/v1/super-admin/users/{id}/role    {role:"ADMIN"}
        self-demotion or demoting last SUPER_ADMIN → 409 INVALID_OPERATION
PATCH /api/v1/super-admin/users/{id}/status  {enabled:false}
        self-disable → 409 INVALID_OPERATION

POST   /api/v1/super-admin/categories        {name,description}    ← 201 (duplicate name 409)
PUT    /api/v1/super-admin/categories/{id}
DELETE /api/v1/super-admin/categories/{id}   ← 204; has products → 409 INVALID_OPERATION

GET /api/v1/super-admin/orders?userId=&status=&from=&to=&page=
GET /api/v1/super-admin/orders/{id}
```

## 11. Error Handling Flow

```
Any layer throws exception
   → GlobalExceptionHandler picks handler by type
   → builds ErrorResponse {timestamp,status,error,code,message,path,fieldErrors?,details?}
   → logs (warn for 4xx, error with stack for 5xx)
   → client never sees stack trace
```

## 12. End-to-End Demo Script (for README & video)

1. Login as seeded SUPER_ADMIN.
2. Create categories `Electronics`, `Books`.
3. Register a normal user → SUPER_ADMIN promotes them to ADMIN.
4. ADMIN creates products (stock 5, 1, 10) and disables one.
5. Register a USER; browse by category (disabled product hidden).
6. USER adds items, validates cart (shows OK), adds address.
7. Checkout succeeds → stock reduced → order visible.
8. Try to buy more than stock → 409.
9. Payment failure demo → 402, stock unchanged.
10. SUPER_ADMIN views all orders.
