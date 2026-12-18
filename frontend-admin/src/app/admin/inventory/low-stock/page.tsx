"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money } from "@/components/money";
import type { AdminProductResponse } from "@/types";

export default function LowStockPage() {
  const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [threshold, setThreshold] = useState(5);
  const [items, setItems] = useState<AdminProductResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("ADMIN")) { router.push("/"); return null; }

  async function load(t: number) {
    setLoading(true);
    try { setItems(await api.get<AdminProductResponse[]>(`/admin/inventory/low-stock?threshold=${t}`)); }
    catch (e: any) { setError(e?.message || "Failed to load"); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(threshold); }, [threshold]);

  return (
    <div className="mx-auto max-w-5xl px-4 py-12">
      <Link href="/admin/products" className="text-[12px] font-medium uppercase tracking-wider text-accent underline">← Admin products</Link>
      <div className="flex flex-wrap items-end justify-between gap-4 mt-4 mb-8">
        <h1 className="text-4xl font-bold tracking-tight">Low stock</h1>
        <label className="flex items-center gap-2 text-sm text-ink-soft">At or below
          <input type="number" min="0" value={threshold} onChange={(e) => setThreshold(Math.max(0, Number(e.target.value) || 0))} className="w-20 rounded border border-border px-2 py-1.5 text-ink bg-ground" />
        </label>
      </div>
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      {loading ? <p className="text-ink-soft">Loading…</p> : items.length === 0 ? <p className="text-ink-soft">Nothing at or below {threshold}.</p> : (
        <div className="rounded border border-border overflow-hidden">
          <table className="w-full text-left">
            <thead><tr className="border-b border-border bg-ground-soft"><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Product</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft text-right">Stock</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft text-right">Price</th><th className="py-3 px-4" /></tr></thead>
            <tbody className="divide-y divide-border bg-ground">
              {items.map((p) => (
                <tr key={p.id}><td className="py-3 px-4">{p.name}<div className="text-[11px] text-ink-soft">{p.sku}</div></td><td className="py-3 px-4 text-right font-bold text-stock-low">{p.availableQuantity}</td><td className="py-3 px-4 text-right"><Money value={p.price} /></td><td className="py-3 px-4 text-right"><Link href={`/admin/products/${p.id}/edit`} className="text-accent font-bold text-sm underline">Restock</Link></td></tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
