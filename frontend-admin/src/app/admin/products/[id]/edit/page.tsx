"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { StockBadge } from "@/components/money";
import type { AdminProductResponse, CategoryResponse, PageResponse } from "@/types";

function EditProductPageInner() {
  const params = useParams(); const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [p, setP] = useState<AdminProductResponse | null>(null);
  const [cats, setCats] = useState<CategoryResponse[]>([]);
  const [msg, setMsg] = useState("");
  const [error, setError] = useState("");
  const [name, setName] = useState(""); const [sku, setSku] = useState(""); const [desc, setDesc] = useState("");
  const [price, setPrice] = useState(""); const [mode, setMode] = useState<"SET" | "ADJUST">("SET"); const [qty, setQty] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("ADMIN")) { router.push("/"); return null; }

  async function load() {
    try {
      const res = await api.get<PageResponse<AdminProductResponse>>(`/admin/products?status=ALL&q=&page=0&size=100`);
      const found = res.content.find((x) => x.id === Number(params.id));
      if (!found) { setError("Product not found in list (use search in admin list with larger page)."); return; }
      setP(found); setName(found.name); setSku(found.sku); setDesc(found.description ?? ""); setPrice(String(found.price));
      api.get<CategoryResponse[]>("/categories").then(setCats).catch(() => {});
    } catch (e: any) { setError(e?.message || "Failed to load"); }
  }
  useEffect(() => { load(); }, [params.id]);

  async function run(fn: () => Promise<AdminProductResponse>, ok: string) {
    setError(""); setMsg("");
    try { const r = await fn(); setP(r); setMsg(ok); }
    catch (e: any) { setError(e?.message || "Save failed"); }
  }
  if (!p) return <div className="mx-auto max-w-3xl px-4 py-12 text-center text-ink-soft">{error || "Loading product…"}</div>;

  const inputCls = "w-full rounded border border-border px-3 py-2 bg-ground text-ink";
  const section = "rounded border border-border bg-ground-soft p-5 space-y-3";

  return (
    <div className="mx-auto max-w-3xl px-4 py-12">
      <Link href="/admin/products" className="text-[12px] font-medium uppercase tracking-wider text-accent underline">← Admin products</Link>
      <div className="flex items-end justify-between gap-4 mt-4 mb-8">
        <h1 className="text-4xl font-bold tracking-tight">{p.name}</h1>
        <StockBadge quantity={p.availableQuantity} />
      </div>
      <p className="text-sm text-ink-soft mb-6">{p.sku} · {p.categoryName} · enabled: {p.enabled ? "yes" : "no"}</p>
      {msg && <div className="mb-4 p-3 rounded border border-stock-ok bg-stock-ok-soft text-stock-ok text-sm">{msg}</div>}
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}

      <div className={section}>
        <h2 className="font-bold">Details</h2>
        <input value={name} onChange={(e) => setName(e.target.value)} className={inputCls} placeholder="Name" />
        <input value={sku} onChange={(e) => setSku(e.target.value)} className={inputCls} placeholder="SKU" />
        <textarea value={desc} onChange={(e) => setDesc(e.target.value)} className={inputCls} rows={2} placeholder="Description" />
        <button onClick={() => run(() => api.put<AdminProductResponse>(`/admin/products/${p.id}`, { name, sku, description: desc || undefined }), "Details saved")} className="rounded bg-accent px-4 py-2 text-white font-bold text-sm">Save details</button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 mt-4">
        <div className={section}>
          <h2 className="font-bold">Price</h2>
          <input type="number" min="0.01" step="0.01" value={price} onChange={(e) => setPrice(e.target.value)} className={inputCls} />
          <button onClick={() => run(() => api.patch<AdminProductResponse>(`/admin/products/${p.id}/price`, { price: Number(price) }), "Price saved")} className="rounded bg-accent px-4 py-2 text-white font-bold text-sm">Save price</button>
        </div>
        <div className={section}>
          <h2 className="font-bold">Inventory ({p.availableQuantity} now)</h2>
          <div className="flex gap-2">
            <select value={mode} onChange={(e) => setMode(e.target.value as any)} className={inputCls}><option>SET</option><option>ADJUST</option></select>
            <input type="number" value={qty} onChange={(e) => setQty(e.target.value)} placeholder={mode === "SET" ? "Quantity" : "+/- delta"} className={inputCls} />
          </div>
          <button onClick={() => run(() => api.patch<AdminProductResponse>(`/admin/products/${p.id}/inventory`, { mode, quantity: Number(qty) }), "Inventory saved")} className="rounded bg-accent px-4 py-2 text-white font-bold text-sm">Apply</button>
        </div>
        <div className={section}>
          <h2 className="font-bold">Category</h2>
          <select defaultValue={p.categoryId} id="catpick" className={inputCls}>{cats.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</select>
          <button onClick={() => { const v = Number((document.getElementById("catpick") as HTMLSelectElement)?.value); run(() => api.patch<AdminProductResponse>(`/admin/products/${p.id}/category`, { categoryId: v }), "Category saved"); }} className="rounded bg-accent px-4 py-2 text-white font-bold text-sm">Assign category</button>
        </div>
        <div className={section}>
          <h2 className="font-bold">Visibility</h2>
          <p className="text-sm text-ink-soft">{p.enabled ? "Visible in storefront." : "Hidden from shoppers (still in admin list)."}</p>
          <button onClick={() => run(() => api.patch<AdminProductResponse>(`/admin/products/${p.id}/status`, { enabled: !p.enabled }), p.enabled ? "Disabled" : "Enabled")} className={`rounded px-4 py-2 font-bold text-sm border ${p.enabled ? "border-stock-zero text-stock-zero" : "border-stock-ok text-stock-ok"}`}>{p.enabled ? "Disable product" : "Enable product"}</button>
        </div>
      </div>
    </div>
  );
}

export default function EditProductPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Loading…</div>}>
      <EditProductPageInner />
    </Suspense>
  );
}
