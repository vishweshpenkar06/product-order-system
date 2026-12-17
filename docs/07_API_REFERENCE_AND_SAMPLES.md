# 07 — API Reference & Sample Requests

> Complete endpoint list (the README "API list") plus copy-paste curl samples. Base URL: `http://localhost:8080/api/v1`.
> Tokens: capture from login responses into shell variables (see §3).

---

## 1. Endpoint Reference

### Auth
| Method | Path | Role | Description | Success |
|--------|------|------|-------------|---------|
| POST | `/auth/register` | public | Register a USER | 201 |
| POST | `/auth/login` | public | Login, get JWT | 200 |
| GET | `/auth/me` | any auth | Current user | 200 |

### Catalog (public)
| Method | Path | Role | Description |
|--------|------|------|-------------|
| GET | `/categories` | public | List categories |
| GET | `/categories/{id}` | public | Category details |
| GET | `/products` | public | Enabled products. Query: `categoryId, q, page, size, sort` |
| GET | `/products/{id}` | public | Enabled product details |

### Cart (USER+)
| Method | Path | Description |
|--------|------|-------------|
| GET | `/cart` | View cart |
| POST | `/cart/items` | Add item `{productId, quantity}` |
| PUT | `/cart/items/{itemId}` | Update quantity `{quantity}` |
| DELETE | `/cart/items/{itemId}` | Remove item |
| DELETE | `/cart` | Clear cart |
| POST | `/cart/validate` | Validate cart, returns issues |

### Addresses (USER+)
| Method | Path | Description |
|--------|------|-------------|
| POST | `/addresses` | Add address |
| GET | `/addresses` | List my addresses |
| PUT | `/addresses/{id}` | Update address |
| DELETE | `/addresses/{id}` | Delete address |

### Orders (USER+)
| Method | Path | Description |
|--------|------|-------------|
| POST | `/orders/checkout` | Validate cart, check inventory, place order |
| GET | `/orders` | My orders (paged) |
| GET | `/orders/{id}` | My order detail |
| POST | `/orders/{id}/cancel` | *(optional)* cancel + restore stock |

### Admin — Products (ADMIN, SUPER_ADMIN)
| Method | Path | Description |
|--------|------|-------------|
| GET | `/admin/products` | All products incl. disabled. Query: `status=ALL\|ENABLED\|DISABLED, categoryId, q, page, size` |
| POST | `/admin/products` | Create product (+ inventory) |
| PUT | `/admin/products/{id}` | Update details |
| PATCH | `/admin/products/{id}/price` | Change price |
| PATCH | `/admin/products/{id}/inventory` | Set / adjust stock |
| PATCH | `/admin/products/{id}/status` | Enable / disable |
| PATCH | `/admin/products/{id}/category` | Assign category |

### Super Admin (SUPER_ADMIN)
| Method | Path | Description |
|--------|------|-------------|
| GET | `/super-admin/users` | List users. Query: `role, enabled, q, page, size` |
| GET | `/super-admin/users/{id}` | User detail |
| PATCH | `/super-admin/users/{id}/role` | Change role |
| PATCH | `/super-admin/users/{id}/status` | Enable / disable user |
| POST | `/super-admin/categories` | Create category |
| PUT | `/super-admin/categories/{id}` | Update category |
| DELETE | `/super-admin/categories/{id}` | Delete category (409 if has products) |
| GET | `/super-admin/orders` | All orders. Query: `userId, status, from, to, page, size` |
| GET | `/super-admin/orders/{id}` | Any order detail |

---

## 2. Request / Response Bodies

**Register**
```json
{ "name": "Asha Rao", "email": "asha@example.com", "password": "Passw0rd123", "phone": "9876543210" }
```
→ `201`
```json
{ "id": 4, "name": "Asha Rao", "email": "asha@example.com", "role": "USER", "enabled": true, "createdAt": "2026-12-17T10:00:00Z" }
```

**Login** → `200`
```json
{ "accessToken": "eyJhbGciOi...", "tokenType": "Bearer", "expiresInSeconds": 7200,
  "user": { "id": 4, "name": "Asha Rao", "email": "asha@example.com", "role": "USER" } }
```

**Create product**
```json
{ "name": "Wireless Mouse", "description": "2.4GHz ergonomic mouse", "sku": "MOU-001",
  "price": 599.00, "categoryId": 1, "initialStock": 25, "enabled": true }
```

**Inventory update** `{ "mode": "SET", "quantity": 40 }` or `{ "mode": "ADJUST", "quantity": -3 }`

**Add address**
```json
{ "fullName": "Asha Rao", "line1": "12 MG Road", "line2": "Near Metro", "city": "Mumbai",
  "state": "Maharashtra", "postalCode": "400001", "country": "India", "phone": "9876543210", "isDefault": true }
```

**Checkout** `{ "addressId": 1, "paymentMethod": "MOCK_CARD", "simulatePaymentFailure": false }`
→ `201`
```json
{ "id": 1, "orderNumber": "ORD-20261217-K3P9QA", "status": "PLACED", "paymentMethod": "MOCK_CARD",
  "paymentStatus": "PAID", "totalAmount": 1198.00,
  "shippingAddress": "Asha Rao, 12 MG Road, Near Metro, Mumbai, Maharashtra 400001, India, Ph: 9876543210",
  "items": [ { "productId": 1, "productName": "Wireless Mouse", "sku": "MOU-001",
               "unitPrice": 599.00, "quantity": 2, "lineTotal": 1198.00 } ],
  "placedAt": "2026-12-17T10:20:00Z" }
```

**Insufficient inventory** → `409`
```json
{ "timestamp": "2026-12-17T10:21:00Z", "status": 409, "error": "Conflict", "code": "INSUFFICIENT_INVENTORY",
  "message": "Insufficient inventory for 1 product(s)", "path": "/api/v1/orders/checkout",
  "fieldErrors": [], "details": [ { "productId": 1, "productName": "Wireless Mouse", "requested": 3, "available": 1 } ] }
```

---

## 3. curl Samples (full flow)

```bash
BASE=http://localhost:8080/api/v1

# 1) Login as seeded super admin
SA=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"superadmin@shopcore.com","password":"SuperAdmin@123"}' | jq -r .accessToken)

# 2) Create category
curl -s -X POST $BASE/super-admin/categories -H "Authorization: Bearer $SA" -H 'Content-Type: application/json' \
  -d '{"name":"Electronics","description":"Gadgets"}'

# 3) Register an admin candidate, then promote
curl -s -X POST $BASE/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Ravi Admin","email":"ravi@example.com","password":"Passw0rd123"}'
curl -s -X PATCH $BASE/super-admin/users/2/role -H "Authorization: Bearer $SA" -H 'Content-Type: application/json' \
  -d '{"role":"ADMIN"}'
AD=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"ravi@example.com","password":"Passw0rd123"}' | jq -r .accessToken)

# 4) Admin creates product (stock 5)
curl -s -X POST $BASE/admin/products -H "Authorization: Bearer $AD" -H 'Content-Type: application/json' \
  -d '{"name":"Wireless Mouse","description":"Ergonomic","sku":"MOU-001","price":599.00,"categoryId":1,"initialStock":5,"enabled":true}'

# 5) Register + login a normal user
curl -s -X POST $BASE/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Asha Rao","email":"asha@example.com","password":"Passw0rd123"}'
US=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"asha@example.com","password":"Passw0rd123"}' | jq -r .accessToken)

# 6) Browse by category
curl -s "$BASE/products?categoryId=1&page=0&size=10&sort=price,asc"

# 7) Cart
curl -s -X POST $BASE/cart/items -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}'
curl -s -X PUT $BASE/cart/items/1 -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{"quantity":3}'
curl -s $BASE/cart -H "Authorization: Bearer $US"

# 8) Address
curl -s -X POST $BASE/addresses -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"fullName":"Asha Rao","line1":"12 MG Road","city":"Mumbai","state":"Maharashtra","postalCode":"400001","country":"India","phone":"9876543210","isDefault":true}'

# 9) Validate, then checkout
curl -s -X POST $BASE/cart/validate -H "Authorization: Bearer $US"
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"MOCK_CARD"}'

# 10) Insufficient stock demo (stock now 2, ask for 5)
curl -s -X POST $BASE/cart/items -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{"productId":1,"quantity":5}'
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"COD"}'          # expect 409

# 11) Payment failure rollback demo
curl -s -X POST $BASE/orders/checkout -H "Authorization: Bearer $US" -H 'Content-Type: application/json' \
  -d '{"addressId":1,"paymentMethod":"MOCK_CARD","simulatePaymentFailure":true}'   # expect 402

# 12) Admin inventory + disable
curl -s -X PATCH $BASE/admin/products/1/inventory -H "Authorization: Bearer $AD" -H 'Content-Type: application/json' \
  -d '{"mode":"ADJUST","quantity":10}'
curl -s -X PATCH $BASE/admin/products/1/status -H "Authorization: Bearer $AD" -H 'Content-Type: application/json' \
  -d '{"enabled":false}'

# 13) Super admin views all orders
curl -s "$BASE/super-admin/orders?page=0&size=20" -H "Authorization: Bearer $SA"

# 14) Authorization failures
curl -i -X POST $BASE/admin/products -H "Authorization: Bearer $US" -H 'Content-Type: application/json' -d '{}'   # 403
curl -i $BASE/cart                                                                                               # 401
curl -i -X PATCH $BASE/super-admin/users/2/role -H "Authorization: Bearer $AD" -H 'Content-Type: application/json' -d '{"role":"USER"}'  # 403
```

## 4. Status Code Cheat-Sheet per Scenario

| Scenario | Expected |
|----------|----------|
| Register duplicate email | 409 `DUPLICATE_RESOURCE` |
| Register weak password | 400 `VALIDATION_FAILED` |
| Wrong password | 401 `INVALID_CREDENTIALS` |
| Add disabled product to cart | 422 `PRODUCT_DISABLED` |
| Add nonexistent product | 404 |
| Checkout with empty cart | 422 `CART_EMPTY` |
| Checkout insufficient stock | 409 `INSUFFICIENT_INVENTORY` |
| Checkout other user's address | 404 |
| Admin sets stock negative | 409 `INVALID_OPERATION` |
| Delete category with products | 409 `INVALID_OPERATION` |
| ADMIN calls super-admin API | 403 `FORBIDDEN` |
| Super admin demotes self | 409 `INVALID_OPERATION` |
