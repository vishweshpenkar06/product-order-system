"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money } from "@/components/money";
import type { OrderResponse } from "@/types";

function SuperAdminOrderDetailPageInner() {
  const params = useParams(); const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [order, setOrder] = useState<OrderResponse | null>(null);
  const [error, setError] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("SUPER_ADMIN")) { router.push("/"); return null; }
  useEffect(() => { api.get<OrderResponse>(`/super-admin/orders/${params.id}`).then(setOrder).catch((e: any) => setError(e?.message || "Not found")); }, [params.id]);
  if (!order) return <div className="mx-auto max-w-3xl px-4 py-12 text-center text-ink-soft">{error || "Loading…"}</div>;
  return (
    <div className="mx-auto max-w-4xl px-4 py-12">
      <Link href="/super-admin/orders" className="text-[12px] font-medium uppercase tracking-wider text-accent underline">← All orders</Link>
      <h1 className="text-4xl font-bold tracking-tight mt-4">{order.orderNumber}</h1>
      <p className="mt-1 text-ink-soft">User #{order.userId} · {new Date(order.placedAt).toLocaleString()} · {order.paymentMethod}/{order.paymentStatus} · <span className="font-bold">{order.status}</span></p>
      <div className="rounded border border-border bg-ground-soft p-5 my-6 text-sm"><span className="font-bold">Shipping:</span> {order.shippingAddress}</div>
      <div className="rounded border border-border overflow-hidden">
        <table className="w-full text-left"><thead><tr className="border-b border-border"><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft">Product</th><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft text-right">Unit</th><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft text-right">Qty</th><th className="py-3 px-5 text-[11px] uppercase tracking-wider text-ink-soft text-right">Total</th></tr></thead>
        <tbody className="divide-y divide-border">{order.items.map((i, idx) => <tr key={idx}><td className="py-3 px-5">{i.productName}<div className="text-[11px] text-ink-soft">{i.sku}</div></td><td className="py-3 px-5 text-right"><Money value={i.unitPrice} /></td><td className="py-3 px-5 text-right">{i.quantity}</td><td className="py-3 px-5 text-right"><Money value={i.lineTotal} /></td></tr>)}</tbody></table>
      </div>
      <div className="mt-4 text-right font-bold">Total <Money value={order.totalAmount} className="text-xl font-bold" /></div>
    </div>
  );
}

export default function SuperAdminOrderDetailPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Loading…</div>}>
      <SuperAdminOrderDetailPageInner />
    </Suspense>
  );
}
