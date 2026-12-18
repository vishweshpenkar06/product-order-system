"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useSearchParams } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money, StockBadge } from "@/components/money";
import type { AdminProductResponse, CategoryResponse, PageResponse } from "@/types";

function AdminProductsPageInner() {
  const router = useRouter();
  const sp = useSearchParams();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [items, setItems] = useState<AdminProductResponse[]>([]);
  const [cats, setCats] = useState<CategoryResponse[]>([]);
  const [page, setPage] = useState(0);
  const [last, setLast] = useState(true);
  const [status, setStatus] = useState(sp.get("status") ?? "ALL");
  const [q, setQ] = useState(sp.get("q") ?? "");
  const [cat, setCat] = useState(sp.get("categoryId") ?? "");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("ADMIN")) { router.push("/"); return null; }

  useEffect(() => { api.get<CategoryResponse[]>("/categories").then(setCats).catch(() => {}); }, []);
  useEffect(() => { load(0, status, q, cat); }, [status, cat]);
  async function load(p: number, s: string, qq: string, c: string) {
    setLoading(true); setError("");
    try {
      const res = await api.get<PageResponse<AdminProductResponse>>(`/admin/products?status=${s}&q=${encodeURIComponent(qq)}${c ? `&categoryId=${c}` : ""}&page=${p}&size=15&sort=createdAt,desc`);
      setItems(p === 0 ? res.content : (prev) => [...prev, ...res.content]);
      setPage(p); setLast(res.last);
    } catch (e: any) { setError(e?.message || "Failed to load products"); }
    finally { setLoading(false); }
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      <div className="flex flex-wrap items-end justify-between gap-4 mb-6">
        <div><h1 className="text-4xl font-bold tracking-tight">Admin products</h1><p className="mt-1 text-ink-soft">All products including disabled.</p></div>
        <div className="flex gap-2">
          <Link href="/admin/inventory/low-stock" className="rounded border border-border px-4 py-2 text-sm hover:bg-ground-soft">Low stock</Link>
          <Link href="/admin/products/new" className="rounded bg-accent px-4 py-2 text-sm text-white font-bold hover:bg-accent-soft hover:text-ink">+ New product</Link>
        </div>
      </div>
      <div className="flex flex-wrap gap-3 mb-6">
        <select value={status} onChange={(e) => setStatus(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground">
          <option>ALL</option><option>ENABLED</option><option>DISABLED</option>
        </select>
        <select value={cat} onChange={(e) => setCat(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground">
          <option value="">All categories</option>
          {cats.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search name…" className="rounded border border-border px-3 py-2 bg-ground" />
        <button onClick={() => load(0, status, q, cat)} className="rounded border border-border px-4 py-2 hover:bg-ground-soft">Search</button>
      </div>
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      <div className="rounded border border-border overflow-hidden">
        <table className="w-full text-left">
          <thead><tr className="border-b border-border bg-ground-soft"><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Product</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Category</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft text-right">Price</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Stock</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Enabled</th><th className="py-3 px-4" /></tr></thead>
          <tbody className="divide-y divide-border bg-ground">
            {items.map((p) => (
              <tr key={p.id} className="hover:bg-ground-soft">
                <td className="py-3 px-4"><div className="font-medium">{p.name}</div><div className="text-[11px] text-ink-soft">{p.sku}</div></td>
                <td className="py-3 px-4 text-sm">{p.categoryName}</td>
                <td className="py-3 px-4 text-right"><Money value={p.price} /></td>
                <td className="py-3 px-4"><StockBadge quantity={p.availableQuantity} /></td>
                <td className="py-3 px-4 text-sm">{p.enabled ? "Yes" : "No"}</td>
                <td className="py-3 px-4 text-right"><Link href={`/admin/products/${p.id}/edit`} className="text-accent font-bold text-sm underline">Edit</Link></td>
              </tr>
            ))}
          </tbody>
        </table>
        {loading && <p className="p-4 text-ink-soft">Loading…</p>}
        {!loading && items.length === 0 && <p className="p-8 text-center text-ink-soft">No products match.</p>}
      </div>
      {!last && <button onClick={() => load(page + 1, status, q, cat)} className="mt-4 rounded border border-border px-4 py-2">Load more</button>}
    </div>
  );
}

export default function AdminProductsPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Loading…</div>}>
      <AdminProductsPageInner />
    </Suspense>
  );
}
