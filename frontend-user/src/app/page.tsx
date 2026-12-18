import { Suspense } from "react";
import Link from "next/link";
import { api } from "@/lib/api";
import { StockTile, StockBar } from "@/components/stock-tile";
import { formatMoney } from "@/components/money";
import type { CategoryResponse, PageResponse, ProductResponse } from "@/types";

async function HomeInner() {
  let products: ProductResponse[] = [];
  let total = 0;
  let categories: CategoryResponse[] = [];
  try {
    const [p, c] = await Promise.all([
      api.get<PageResponse<ProductResponse>>("/products?page=0&size=6&sort=createdAt,desc"),
      api.get<CategoryResponse[]>("/categories"),
    ]);
    products = p.content; total = p.totalElements; categories = c;
  } catch { /* backend offline: hero still renders, shelf shows empty state */ }

  const lowStock = products.filter((p) => p.availableQuantity <= 5);
  const inStockCount = products.filter((p) => p.availableQuantity > 0).length;

  return (
    <>
      <section className="mx-auto max-w-7xl px-4 pt-14 pb-10 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 gap-10 lg:grid-cols-12 lg:gap-14">
          <div className="fade-up lg:col-span-7">
            <h1 className="font-display text-[44px] font-black leading-[0.98] tracking-tight sm:text-6xl lg:text-7xl">
              Stock you can see.<br />
              <span className="text-accent">Orders you can trust.</span>
            </h1>
            <p className="mt-5 max-w-xl text-lg leading-relaxed text-ink-soft">
              Every product shows its real shelf count. Checkout validates your cart and locks
              inventory before payment — if it sells, it was really there, and someone racing you
              for the last unit gets a clean “sold out”, never a phantom order.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Link href="/categories" className="rounded bg-accent px-6 py-3.5 font-display text-[15px] font-bold uppercase tracking-wide text-white transition hover:bg-accent-deep">
                Browse the shelves
              </Link>
              <Link href="/auth/register" className="rounded border-2 border-ink bg-paper px-6 py-3.5 font-display text-[15px] font-bold uppercase tracking-wide transition hover:border-accent hover:text-accent">
                Create account
              </Link>
            </div>
            <div className="mt-10 flex flex-wrap gap-x-10 gap-y-4 border-t-2 border-ink/10 pt-6">
              <div><div className="font-display text-3xl font-black">{total || "—"}</div><div className="text-[12px] font-semibold uppercase tracking-wider text-ink-soft">Products live</div></div>
              <div><div className="font-display text-3xl font-black">{categories.length || "—"}</div><div className="text-[12px] font-semibold uppercase tracking-wider text-ink-soft">Categories</div></div>
              <div><div className="font-display text-3xl font-black text-stock-low">{lowStock.length}</div><div className="text-[12px] font-semibold uppercase tracking-wider text-ink-soft">Low on this shelf</div></div>
              <div><div className="font-display text-3xl font-black text-stock-ok">{inStockCount}</div><div className="text-[12px] font-semibold uppercase tracking-wider text-ink-soft">In stock now</div></div>
            </div>
          </div>

          {/* Shelf board */}
          <aside className="fade-up lg:col-span-5" style={{ animationDelay: "120ms" }}>
            <div className="rounded-md bg-ink p-5 text-ground sm:p-6">
              <div className="flex items-center justify-between">
                <h2 className="font-display text-lg font-bold">Shelf board</h2>
                <span className="rounded-sm bg-accent px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-white">Live counts</span>
              </div>
              <ul className="mt-4 divide-y divide-ground/10">
                {products.slice(0, 4).map((p) => (
                  <li key={p.id} className="py-3">
                    <Link href={`/p/${p.id}`} className="group flex items-center justify-between gap-3">
                      <span className="min-w-0">
                        <span className="block truncate font-semibold group-hover:text-accent-soft">{p.name}</span>
                        <span className="block text-[11px] uppercase tracking-wider text-ground/50">{p.sku} · {p.categoryName}</span>
                      </span>
                      <span className="shrink-0 text-right">
                        <span className="block font-display font-bold">{formatMoney(p.price)}</span>
                        <span className={`block text-[11px] font-bold uppercase tracking-wider ${p.availableQuantity <= 0 ? "text-red-300" : p.availableQuantity <= 5 ? "text-amber-300" : "text-green-300"}`}>
                          {p.availableQuantity} left
                        </span>
                      </span>
                    </Link>
                    <div className="mt-2 opacity-80"><StockBar quantity={p.availableQuantity} /></div>
                  </li>
                ))}
                {products.length === 0 && <li className="py-6 text-ground/60 text-sm">Shelf is empty — start the API on port 18080 and refresh.</li>}
              </ul>
              <Link href="/categories" className="mt-4 block text-center rounded bg-ground px-4 py-2.5 font-display text-sm font-bold uppercase tracking-wide text-ink transition hover:bg-accent hover:text-white">
                See every shelf
              </Link>
            </div>
          </aside>
        </div>
      </section>

      <section className="mx-auto max-w-7xl px-4 pb-20 sm:px-6 lg:px-8">
        <div className="mb-6 flex items-end justify-between gap-4">
          <h2 className="font-display text-3xl font-extrabold tracking-tight">On the shelf now</h2>
          <Link href="/categories" className="shrink-0 font-bold text-accent underline underline-offset-4 hover:text-accent-deep">All categories →</Link>
        </div>
        {products.length === 0 ? (
          <p className="py-10 text-ink-soft">No products right now (is the API running on port 18080?).</p>
        ) : (
          <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {products.map((p, i) => (
              <Link key={p.id} href={`/p/${p.id}`} className="block rounded-md focus-visible:outline-accent">
                <StockTile product={p} variant="grid" animationDelay={i * 70} />
              </Link>
            ))}
          </div>
        )}
      </section>
    </>
  );
}

export default function HomePage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-7xl px-4 py-16 text-ink-soft">Loading the shelves…</div>}>
      <HomeInner />
    </Suspense>
  );
}
