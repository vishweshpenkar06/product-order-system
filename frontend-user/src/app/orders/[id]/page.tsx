"use client";

import { Suspense, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money } from "@/components/money";
import type { OrderResponse } from "@/types";

function OrderDetailPageInner() {
  const params = useParams();
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();
  const [order, setOrder] = useState<OrderResponse | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }

  useEffect(() => {
    api.get<OrderResponse>(`/orders/${params.id}`).then(setOrder).catch((e: any) => setError(e?.message || "Order not found"));
  }, [params.id]);

  async function cancel() {
    if (!confirm("Cancel this order? Stock will be restored.")) return;
    setBusy(true); setError("");
    try { setOrder(await api.post<OrderResponse>(`/orders/${order!.id}/cancel`)); }
    catch (e: any) { setError(e?.message || "Could not cancel"); }
    finally { setBusy(false); }
  }

  if (!order) return <div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">{error || "Loading order…"}</div>;

  return (
    <div className="mx-auto max-w-5xl px-4 py-12">
      <Link href="/orders" className="inline-block mb-6 text-[12px] font-medium uppercase tracking-wider text-accent underline">← All orders</Link>
      <div className="flex flex-wrap items-start justify-between gap-4 mb-8">
        <div>
          <h1 className="text-4xl font-bold tracking-tight">{order.orderNumber}</h1>
          <p className="mt-1 text-ink-soft">{new Date(order.placedAt).toLocaleString()} · {order.paymentMethod} / {order.paymentStatus}</p>
        </div>
        <div className="text-right">
          <div className={`text-[12px] font-bold uppercase tracking-wider ${order.status === "CANCELLED" ? "text-stock-zero" : "text-stock-ok"}`}>{order.status}</div>
          <Money value={order.totalAmount} className="text-2xl font-bold" />
        </div>
      </div>
      {error && <div className="mb-6 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      <div className="rounded border border-border bg-ground-soft p-5 mb-6 text-sm"><span className="font-bold">Shipping:</span> {order.shippingAddress}</div>
      <div className="rounded border border-border overflow-hidden">
        <table className="w-full text-left">
          <thead><tr className="border-b border-border"><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft">Product</th><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft text-right">Unit</th><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft text-right">Qty</th><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft text-right">Total</th></tr></thead>
          <tbody className="divide-y divide-border">
            {order.items.map((i, idx) => (
              <tr key={idx}><td className="py-3 px-5">{i.productName}<div className="text-[11px] text-ink-soft">{i.sku}</div></td><td className="py-3 px-5 text-right"><Money value={i.unitPrice} /></td><td className="py-3 px-5 text-right">{i.quantity}</td><td className="py-3 px-5 text-right"><Money value={i.lineTotal} /></td></tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className="mt-3 text-[11px] text-ink-soft">Prices and product names are snapshots from purchase time.</p>
      {order.status === "PLACED" && (
        <button onClick={cancel} disabled={busy} className="mt-6 rounded border border-stock-zero px-5 py-2.5 text-stock-zero font-bold text-sm hover:bg-stock-zero hover:text-white transition disabled:opacity-50">
          {busy ? "Cancelling…" : "Cancel order (restores stock)"}
        </button>
      )}
    </div>
  );
}

export default function OrderDetailPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Loading…</div>}>
      <OrderDetailPageInner />
    </Suspense>
  );
}
