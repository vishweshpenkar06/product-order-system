"use client";

import { Suspense, useEffect, useRef, useState, useTransition } from "react";
import { useParams, useSearchParams, useRouter } from "next/navigation";
import Link from "next/link";
import { api } from "@/lib/api";
import { StockTile } from "@/components/stock-tile";
import { useAuthStore } from "@/stores/auth";
import { useCartStore } from "@/stores/cart";
import type { CategoryResponse, ProductResponse } from "@/types";

const COLORS: Record<string, string> = {
  Electronics: "#c86a36", Books: "#4f7d53", "Home & Kitchen": "#8a6d3b", Fashion: "#9c4f6d",
};

function CategoryInner() {
  const params = useParams();
  const searchParams = useSearchParams();
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();
  const addItem = useCartStore((s) => s.addItem);
  const categoryId = params.id ? Number(params.id) : NaN;

  const [category, setCategory] = useState<CategoryResponse | null>(null);
  const [products, setProducts] = useState<ProductResponse[]>([]);
  const [pageInfo, setPageInfo] = useState<{ page: number; last: boolean; totalElements: number } | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [addedId, setAddedId] = useState<number | null>(null);
  const [isPending, startTransition] = useTransition();
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const page = Number(searchParams.get("page") ?? "0");
  const size = 12;
  const q = searchParams.get("q") ?? "";
  const sort = searchParams.get("sort") ?? "createdAt,desc";

  const [qInput, setQInput] = useState(q);
  const [sortInput, setSortInput] = useState(sort);

  useEffect(() => {
    api.get<CategoryResponse[]>("/categories").then((cs) => {
      setCategory(cs.find((c) => c.id === categoryId) ?? null);
    }).catch(() => {});
  }, [categoryId]);

  async function fetchProducts(p: number) {
    setLoading(true);
    try {
      const res = await api.get<{ content: ProductResponse[]; page: number; totalElements: number; last: boolean }>(
        `/products?categoryId=${categoryId}&q=${encodeURIComponent(q)}&page=${p}&size=${size}&sort=${encodeURIComponent(sort)}`
      );
      setProducts(p === 0 ? res.content : (prev) => [...prev, ...res.content]);
      setPageInfo({ page: res.page, last: res.last, totalElements: res.totalElements });
    } catch (e: any) { setError(e?.message || "Failed to load products"); }
    finally { setLoading(false); }
  }

  useEffect(() => { fetchProducts(page); }, [categoryId, q, sort, page]);

  function pushParams(nextQ: string, nextSort: string) {
    const sp = new URLSearchParams();
    if (nextQ) sp.set("q", nextQ);
    if (nextSort !== "createdAt,desc") sp.set("sort", nextSort);
    router.replace(`/c/${categoryId}${sp.toString() ? `?${sp}` : ""}`, { scroll: false });
  }

  function onSearch(v: string) {
    setQInput(v);
    if (timer.current) clearTimeout(timer.current);
    timer.current = setTimeout(() => pushParams(v, sortInput), 350);
  }
  function onSort(v: string) { setSortInput(v); pushParams(qInput, v); }

  async function handleAdd(id: number) {
    if (!isAuthenticated()) { router.push("/auth/login"); return; }
    try {
      await addItem(id, 1);
      setAddedId(id);
      setTimeout(() => setAddedId((cur) => (cur === id ? null : cur)), 1600);
    } catch { /* cart page will surface errors */ }
  }

  const color = COLORS[category?.name ?? ""] ?? "#6b645c";

  return (
    <div className="mx-auto max-w-7xl px-4 py-10 sm:px-6 lg:px-8">
      <Link href="/categories" className="text-[11px] font-bold uppercase tracking-wider text-accent underline underline-offset-4">← All shelves</Link>

      <div className="mt-4 overflow-hidden rounded-md" style={{ background: color }}>
        <div className="flex flex-wrap items-end justify-between gap-4 p-6 text-white sm:p-8">
          <div>
            <div className="text-[11px] font-bold uppercase tracking-[0.2em] opacity-80">Category</div>
            <h1 className="font-display text-4xl font-black tracking-tight sm:text-5xl">{category?.name ?? "…"}</h1>
            <p className="mt-1 max-w-lg text-[15px] opacity-85">
              {category?.description || "Live shelf counts on every product below."}
            </p>
          </div>
          <div className="text-right">
            <div className="font-display text-4xl font-black">{pageInfo ? pageInfo.totalElements : "—"}</div>
            <div className="text-[11px] font-bold uppercase tracking-wider opacity-80">Products</div>
          </div>
        </div>
      </div>

      <div className="mt-6 flex flex-col gap-3 sm:flex-row sm:items-center">
        <div className="relative flex-1">
          <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-soft">⌕</span>
          <input
            value={qInput}
            onChange={(e) => onSearch(e.target.value)}
            placeholder="Search this shelf…"
            className="w-full rounded border border-border bg-paper py-2.5 pl-9 pr-3 text-ink placeholder:text-ink-soft/60"
          />
        </div>
        <select value={sortInput} onChange={(e) => onSort(e.target.value)} className="rounded border border-border bg-paper px-3 py-2.5 text-ink" aria-label="Sort products">
          <option value="createdAt,desc">Newest first</option>
          <option value="createdAt,asc">Oldest first</option>
          <option value="price,asc">Price: low to high</option>
          <option value="price,desc">Price: high to low</option>
          <option value="name,asc">Name A to Z</option>
          <option value="name,desc">Name Z to A</option>
        </select>
      </div>

      {addedId != null && (
        <div className="mt-4 rounded border border-stock-ok bg-stock-ok-soft px-4 py-2.5 text-sm font-semibold text-stock-ok">
          Added to cart — <Link href="/cart" className="underline">view cart</Link>
        </div>
      )}
      {error && <div className="mt-4 rounded border border-stock-zero bg-stock-zero-soft px-4 py-3 text-sm text-stock-zero">{error}</div>}

      {loading && products.length === 0 ? (
        <div className="mt-8 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, i) => (
            <div key={i} className="overflow-hidden rounded-md border border-border bg-paper">
              <div className="skeleton h-[150px]" />
              <div className="space-y-3 p-4"><div className="skeleton h-4 w-2/3" /><div className="skeleton h-3 w-1/2" /><div className="skeleton h-3 w-full" /><div className="skeleton h-6 w-24" /></div>
            </div>
          ))}
        </div>
      ) : products.length === 0 ? (
        <div className="mt-8 rounded-md border border-dashed border-border bg-paper py-20 text-center">
          <div className="font-display text-5xl font-black text-ink/20">EMPTY</div>
          <p className="mt-3 text-ink-soft">No products match{q ? ` “${q}”` : ""} on this shelf yet.</p>
          {q && <button onClick={() => { setQInput(""); pushParams("", sortInput); }} className="mt-4 rounded border border-accent px-4 py-2 text-sm font-bold text-accent">Clear search</button>}
        </div>
      ) : (
        <div className="mt-8 grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {products.map((p, i) => (
            <div key={p.id} className={addedId === p.id ? "rounded-md outline outline-2 outline-stock-ok" : ""}>
              <Link href={`/p/${p.id}`} className="block">
                <StockTile product={p} variant="grid" animationDelay={i * 60} onAdd={isAuthenticated() ? handleAdd : undefined} />
              </Link>
            </div>
          ))}
        </div>
      )}

      {pageInfo && !pageInfo.last && (
        <div className="mt-10 text-center">
          <button onClick={() => fetchProducts(pageInfo.page + 1)} disabled={isPending || loading} className="rounded border-2 border-ink bg-paper px-6 py-3 font-display text-sm font-bold uppercase tracking-wide transition hover:border-accent hover:text-accent disabled:opacity-50">
            Load more products
          </button>
        </div>
      )}
    </div>
  );
}

export default function CategoryPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-7xl px-4 py-12 text-ink-soft">Loading shelf…</div>}>
      <CategoryInner />
    </Suspense>
  );
}
