# Assumptions & Decisions

Recorded per 00_MASTER_PROMPT §1 (TRD wins on tech, PRD on behaviour, Schema on DB).

1. **JDK:** Host has only Java 25; spec fixes Java 17 + Boot 3.3.x. Build/test/run via Docker
   `eclipse-temurin:17` / `maven:3.9-eclipse-temurin-17` images; pom targets Java 17, Boot 3.3.5.
2. **Cod payment:** COD orders are `PLACED` with `paymentStatus=PENDING`; `MOCK_CARD` success → `PAID`.
   `simulatePaymentFailure=true` only affects MOCK_CARD and forces 402 + full rollback.
3. **PRICE_CHANGED:** detected by comparing `cart_items.price_at_add` with the product's current
   price; non-blocking warning — checkout always charges the current price (snapshot at order time).
4. **Cart validate vs checkout:** `/cart/validate` reports INSUFFICIENT_STOCK as blocking
   (`valid=false`). Inside checkout, disabled/missing products fail first with 422 INVALID_CART,
   then stock is re-checked under row lock and fails with 409 INSUFFICIENT_INVENTORY (TRD §6).
5. **Add-to-cart stock check:** none (per 07 demo step 10–11, a cart may hold more than stock;
   enforcement happens at validate/checkout). Cart add never reserves stock (INV-5).
6. **Ownership failures:** return 404 (not 403) to avoid leaking other users' resource existence.
7. **Cart quantity cap:** merged quantity >100 → 409 INVALID_OPERATION (`quantity must not exceed 100`).
8. **Cancel order (N-1):** only `PLACED` orders of the caller can be cancelled; stock restored
   under the same pessimistic lock ordering; status → CANCELLED (kept in history).
9. **Order address snapshot:** single formatted TEXT line (orders.shipping_address), built at checkout.
10. **Sort whitelist:** only `name`, `price`, `createdAt` (+ direction); unknown fields fall back to `createdAt,desc`.
11. **GitHub:** public repo `vishweshpenkar06/product-order-system` (assignment deliverable), `main` branch,
    one conventional commit per implementation phase, tag `v1.0.0` at delivery.
12. **Single role per user** (`users.role_id`); hierarchy via Spring `RoleHierarchy`, DB re-read per request.
