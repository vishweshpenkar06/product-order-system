"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import type { CategoryResponse } from "@/types";

export default function NewProductPage() {
  const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [cats, setCats] = useState<CategoryResponse[]>([]);
  const [form, setForm] = useState({ name: "", description: "", sku: "", price: "", categoryId: "", initialStock: "0", enabled: true });
  const [error, setError] = useState("");
  const [fields, setFields] = useState<string[]>([]);
  const [busy, setBusy] = useState(false);
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("ADMIN")) { router.push("/"); return null; }
  useEffect(() => { api.get<CategoryResponse[]>("/categories").then((c) => { setCats(c); if (c[0]) setForm((f) => ({ ...f, categoryId: String(c[0].id) })); }).catch(() => {}); }, []);

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(""); setFields([]);
    try {
      const created = await api.post<any>("/admin/products", {
        name: form.name, description: form.description || undefined, sku: form.sku,
        price: Number(form.price), categoryId: Number(form.categoryId),
        initialStock: Number(form.initialStock), enabled: form.enabled,
      });
      router.push(`/admin/products/${created.id}/edit`);
    } catch (err: any) {
      setError(err?.message || "Could not create product");
      if (err instanceof ApiError) setFields(err.fieldErrors.map((f) => `${f.field}: ${f.message}`));
    } finally { setBusy(false); }
  }

  const inputCls = "w-full rounded border border-border px-3 py-2 bg-ground text-ink";
  return (
    <div className="mx-auto max-w-2xl px-4 py-12">
      <Link href="/admin/products" className="text-[12px] font-medium uppercase tracking-wider text-accent underline">← Admin products</Link>
      <h1 className="text-4xl font-bold tracking-tight mt-4 mb-8">New product</h1>
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}{fields.length > 0 && <ul className="list-disc pl-5 mt-1">{fields.map((f, i) => <li key={i}>{f}</li>)}</ul>}</div>}
      <form onSubmit={submit} className="space-y-4">
        <div><label className="block text-sm font-medium text-ink-soft mb-1">Name</label><input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className={inputCls} /></div>
        <div><label className="block text-sm font-medium text-ink-soft mb-1">SKU</label><input required value={form.sku} onChange={(e) => setForm({ ...form, sku: e.target.value })} className={inputCls} /></div>
        <div><label className="block text-sm font-medium text-ink-soft mb-1">Description</label><textarea value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className={inputCls} rows={3} /></div>
        <div className="grid grid-cols-2 gap-4">
          <div><label className="block text-sm font-medium text-ink-soft mb-1">Price</label><input required type="number" min="0.01" step="0.01" value={form.price} onChange={(e) => setForm({ ...form, price: e.target.value })} className={inputCls} /></div>
          <div><label className="block text-sm font-medium text-ink-soft mb-1">Initial stock</label><input required type="number" min="0" value={form.initialStock} onChange={(e) => setForm({ ...form, initialStock: e.target.value })} className={inputCls} /></div>
        </div>
        <div><label className="block text-sm font-medium text-ink-soft mb-1">Category</label><select required value={form.categoryId} onChange={(e) => setForm({ ...form, categoryId: e.target.value })} className={inputCls}>{cats.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</select></div>
        <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={form.enabled} onChange={(e) => setForm({ ...form, enabled: e.target.checked })} className="accent-[#c86a36]" /> Enabled (visible in storefront)</label>
        <button disabled={busy} className="rounded bg-accent px-6 py-3 text-white font-bold uppercase tracking-wider hover:bg-accent-soft hover:text-ink transition disabled:opacity-50">{busy ? "Creating…" : "Create product"}</button>
      </form>
    </div>
  );
}
