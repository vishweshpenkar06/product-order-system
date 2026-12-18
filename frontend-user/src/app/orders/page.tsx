"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money } from "@/components/money";
import type { OrderResponse, PageResponse } from "@/types";

export default function OrdersPage() {
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [page, setPage] = useState(0);
  const [last, setLast] = useState(true);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }

  useEffect(() => { load(page); }, [page]);
  async function load(p: number) {
    setLoading(true);
    try {
      const res = await api.get<PageResponse<OrderResponse>>(`/orders?page=${p}&size=10`);
      setOrders(p === 0 ? res.content : (prev) => [...prev, ...res.content]);
      setLast(res.last);
    } catch (e: any) { setError(e?.message || "Failed to load orders"); }
    finally { setLoading(false); }
  }

  return (
    <div className="mx-auto max-w-5xl px-4 py-12">
      <h1 className="text-4xl font-bold tracking-tight mb-8">My orders</h1>
      {error && <div className="mb-6 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      {loading && orders.length === 0 ? <p className="text-ink-soft">Loading orders…</p> :
       orders.length === 0 ? <p className="text-ink-soft">No orders yet. <Link href="/categories" className="text-accent underline">Browse products</Link></p> : (
        <div className="space-y-3">
          {orders.map((o) => (
            <Link key={o.id} href={`/orders/${o.id}`} className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded border border-border bg-ground-soft p-4 hover:border-accent transition">
              <div>
                <span className="font-bold">{o.orderNumber}</span>{" "}
                <span className={`text-[11px] font-bold uppercase tracking-wider ${o.status === "CANCELLED" ? "text-stock-zero" : "text-stock-ok"}`}>{o.status}</span>
                <div className="text-sm text-ink-soft">{new Date(o.placedAt).toLocaleString()} · {o.items.length} item(s) · {o.paymentMethod} / {o.paymentStatus}</div>
              </div>
              <Money value={o.totalAmount} className="font-bold text-lg" />
            </Link>
          ))}
          {!last && <button onClick={() => setPage(page + 1)} className="rounded border border-border px-4 py-2">Load more</button>}
        </div>
      )}
    </div>
  );
}
