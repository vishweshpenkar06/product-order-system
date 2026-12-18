# ShopCore Frontend

Next.js (App Router) + TypeScript + Tailwind UI for the ShopCore Spring Boot backend
(`../ (backend at repo root)`). Editorial-warehouse design: cream ground, ink type, burnt-orange
accent, drawn product tiles (the API has no product images) with live stock on every tile.

## Run

Backend first (from `../ (backend at repo root)`):

```bash
docker compose up -d postgres
./mvnw spring-boot:run        # API on http://localhost:8080 (or your SERVER_PORT)
```

Frontend:

```bash
cp .env.example .env.local    # set NEXT_PUBLIC_API_URL to the API base, e.g. http://localhost:18080/api/v1
npm install
npm run dev                   # http://localhost:3000
```

Backend repo: https://github.com/vishweshpenkar06/product-order-system · Presentation script: `../ (backend at repo root)/docs/PRESENTATION_SCRIPT.md`

Demo accounts (dev profile seed) — also one-tap buttons on the login page: `superadmin@shopcore.com / SuperAdmin@123`,
`admin@shopcore.com / Admin@1234`, `user@shopcore.com / User@1234`.

## Pages

| Route | Who | What |
|---|---|---|
| `/` | public | Landing + on-the-shelf products (SSR) |
| `/categories`, `/c/:id`, `/p/:id` | public | Category tiles, product grid (sort/page/q), product detail |
| `/cart`, `/checkout` | shoppers | Cart lines, validation issues, address + payment, shortages shown inline |
| `/orders`, `/orders/:id` | owner | Order history, snapshots, cancel (restores stock) |
| `/admin/products`, `/new`, `/:id/edit`, `/admin/inventory/low-stock` | ADMIN+ | Catalog + price/inventory/status/category management |
| `/super-admin/users` | SUPER_ADMIN | Role/status management (self/last-super-admin protected by API) |
| `/super-admin/categories`, `/super-admin/orders` | SUPER_ADMIN | Category CRUD, all orders with filters |

Auth: JWT in localStorage via Zustand (`src/stores/auth.ts`); 401s clear the session and
bounce to `/auth/login`. No refresh token exists in the API (120-minute tokens).

## Verify

```bash
npx tsc --noEmit
npm run build
```
