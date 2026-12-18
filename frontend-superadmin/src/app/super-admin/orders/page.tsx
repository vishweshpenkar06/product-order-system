"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money } from "@/components/money";
import type { OrderResponse, PageResponse } from "@/types";

export default function SuperAdminOrdersPage() {
  const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [page, setPage] = useState(0); const [last, setLast] = useState(true);
  const [userId, setUserId] = useState(""); const [status, setStatus] = useState(""); const [from, setFrom] = useState(""); const [to, setTo] = useState("");
  const [loading, setLoading] = useState(true); const [error, setError] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("SUPER_ADMIN")) { router.push("/"); return null; }

  async function load(p: number) {
    setLoading(true); setError("");
    try {
      const params = new URLSearchParams({ page: String(p), size: "15" });
      if (userId) params.set("userId", userId);
      if (status) params.set("status", status);
      if (from) params.set("from", new Date(from).toISOString());
      if (to) params.set("to", new Date(to).toISOString());
      const res = await api.get<PageResponse<OrderResponse>>(`/super-admin/orders?${params}`);
      setOrders(p === 0 ? res.content : (prev) => [...prev, ...res.content]); setPage(p); setLast(res.last);
    } catch (e: any) { setError(e?.message || "Failed to load orders"); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(0); }, []);

  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      <h1 className="text-4xl font-bold tracking-tight mb-6">All orders</h1>
      <div className="flex flex-wrap gap-3 mb-6">
        <input value={userId} onChange={(e) => setUserId(e.target.value)} placeholder="User ID" className="w-28 rounded border border-border px-3 py-2 bg-ground" />
        <select value={status} onChange={(e) => setStatus(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground"><option value="">Any status</option><option>PLACED</option><option>CANCELLED</option></select>
        <input type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground" />
        <input type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground" />
        <button onClick={() => load(0)} className="rounded border border-border px-4 py-2 hover:bg-ground-soft">Filter</button>
      </div>
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      <div className="rounded border border-border overflow-hidden">
        <table className="w-full text-left">
          <thead><tr className="border-b border-border bg-ground-soft"><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Order</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">User</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Placed</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Status</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft text-right">Total</th></tr></thead>
          <tbody className="divide-y divide-border bg-ground">
            {orders.map((o) => (
              <tr key={o.id} className="hover:bg-ground-soft">
                <td className="py-3 px-4"><Link href={`/super-admin/orders/${o.id}`} className="font-bold text-accent underline">{o.orderNumber}</Link><div className="text-[11px] text-ink-soft">{o.items.length} item(s) · {o.paymentMethod}/{o.paymentStatus}</div></td>
                <td className="py-3 px-4">#{o.userId}</td>
                <td className="py-3 px-4 text-sm text-ink-soft">{new Date(o.placedAt).toLocaleString()}</td>
                <td className="py-3 px-4 text-sm font-bold">{o.status}</td>
                <td className="py-3 px-4 text-right"><Money value={o.totalAmount} /></td>
              </tr>
            ))}
          </tbody>
        </table>
        {loading && <p className="p-4 text-ink-soft">Loading…</p>}
        {!loading && orders.length === 0 && <p className="p-8 text-center text-ink-soft">No orders match.</p>}
      </div>
      {!last && <button onClick={() => load(page + 1)} className="mt-4 rounded border border-border px-4 py-2">Load more</button>}
    </div>
  );
}
