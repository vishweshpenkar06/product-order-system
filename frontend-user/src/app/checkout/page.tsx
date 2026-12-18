"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import { Money } from "@/components/money";
import type { AddressResponse, CartResponse, OrderResponse } from "@/types";

const emptyAddress = {
  fullName: "", line1: "", line2: "", city: "", state: "",
  postalCode: "", country: "India", phone: "", isDefault: true,
};

export default function CheckoutPage() {
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();
  const [cart, setCart] = useState<CartResponse | null>(null);
  const [addresses, setAddresses] = useState<AddressResponse[]>([]);
  const [selected, setSelected] = useState<number | null>(null);
  const [form, setForm] = useState(emptyAddress);
  const [paymentMethod, setPaymentMethod] = useState<"COD" | "MOCK_CARD">("MOCK_CARD");
  const [simulate, setSimulate] = useState(false);
  const [loading, setLoading] = useState(true);
  const [placing, setPlacing] = useState(false);
  const [error, setError] = useState("");
  const [details, setDetails] = useState<string[]>([]);

  if (!isAuthenticated()) { router.push("/auth/login"); return null; }

  useEffect(() => { load(); }, []);
  async function load() {
    setLoading(true);
    try {
      const [c, a] = await Promise.all([
        api.get<CartResponse>("/cart"),
        api.get<AddressResponse[]>("/addresses"),
      ]);
      setCart(c); setAddresses(a);
      const def = a.find((x) => x.isDefault) ?? a[0];
      if (def) setSelected(def.id);
    } catch (e: any) { setError(e?.message || "Failed to load checkout"); }
    finally { setLoading(false); }
  }

  async function addAddress(e: React.FormEvent) {
    e.preventDefault(); setError(""); setDetails([]);
    try {
      const created = await api.post<AddressResponse>("/addresses", { ...form, line2: form.line2 || undefined });
      setAddresses((prev) => [...prev, created]);
      setSelected(created.id);
      setForm(emptyAddress);
    } catch (err: any) {
      setError(err?.message || "Could not save address");
      if (err instanceof ApiError) setDetails(err.fieldErrors.map((f) => `${f.field}: ${f.message}`));
    }
  }

  async function placeOrder() {
    if (!selected) { setError("Please choose or add a delivery address"); return; }
    setError(""); setDetails([]); setPlacing(true);
    try {
      const order = await api.post<OrderResponse>("/orders/checkout", {
        addressId: selected, paymentMethod, simulatePaymentFailure: simulate || undefined,
      });
      router.push(`/orders/${order.id}`);
    } catch (err: any) {
      setError(err?.message || "Checkout failed");
      if (err instanceof ApiError) {
        if (err.code === "INSUFFICIENT_INVENTORY") {
          setDetails((err.details as any[]).map((d) => `${d.productName}: requested ${d.requested}, available ${d.available}`));
        } else if (err.code === "INVALID_CART") {
          setDetails((err.details as any[]).map((d) => `${d.productName ?? d.productId}: ${d.type}`));
        }
        if (err.code === "PAYMENT_FAILED") setDetails((p) => [...p, "Nothing was charged, stock and cart are unchanged. You can retry."]);
      }
      load();
    } finally { setPlacing(false); }
  }

  if (loading) return <div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Loading checkout…</div>;
  if (!cart || cart.items.length === 0)
    return <div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Your cart is empty. <a className="text-accent underline" href="/categories">Browse products</a></div>;

  return (
    <div className="mx-auto max-w-5xl px-4 py-12">
      <h1 className="text-4xl font-bold tracking-tight mb-8">Checkout</h1>
      {(error || details.length > 0) && (
        <div className="mb-6 p-4 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero">
          {error && <p className="font-bold">{error}</p>}
          {details.length > 0 && <ul className="list-disc pl-5 mt-2 text-sm space-y-1">{details.map((d, i) => <li key={i}>{d}</li>)}</ul>}
        </div>
      )}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-10">
        <div className="lg:col-span-2 space-y-8">
          <section>
            <h2 className="text-lg font-bold mb-3">Delivery address</h2>
            <div className="space-y-2">
              {addresses.map((a) => (
                <label key={a.id} className={`flex gap-3 rounded border p-3 cursor-pointer ${selected === a.id ? "border-accent bg-ground-soft" : "border-border"}`}>
                  <input type="radio" name="addr" checked={selected === a.id} onChange={() => setSelected(a.id)} className="mt-1 accent-[#c86a36]" />
                  <span className="text-sm"><span className="font-bold">{a.fullName}</span> — {a.line1}{a.line2 ? `, ${a.line2}` : ""}, {a.city}, {a.state} {a.postalCode}, {a.country} · {a.phone}{a.isDefault ? " · default" : ""}</span>
                </label>
              ))}
              {addresses.length === 0 && <p className="text-sm text-ink-soft">No saved addresses yet — add one below.</p>}
            </div>
          </section>

          <form onSubmit={addAddress} className="rounded border border-border bg-ground-soft p-4 space-y-3">
            <h3 className="font-bold">Add a new address</h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {([["fullName","Full name"],["line1","Line 1"],["line2","Line 2 (optional)"],["city","City"],["state","State"],["postalCode","Postal code"],["country","Country"],["phone","Phone"]] as const).map(([k, label]) => (
                <div key={k}>
                  <label className="block text-xs font-medium text-ink-soft mb-1">{label}</label>
                  <input required={!k.includes("line2")} value={(form as any)[k]} onChange={(e) => setForm({ ...form, [k]: e.target.value })} className="w-full rounded border border-border px-3 py-2 bg-ground" />
                </div>
              ))}
            </div>
            <button className="rounded border border-accent px-4 py-2 text-accent font-bold text-sm hover:bg-accent hover:text-white transition">Save address</button>
          </form>

          <section>
            <h2 className="text-lg font-bold mb-3">Payment</h2>
            <div className="flex gap-3">
              {(["MOCK_CARD", "COD"] as const).map((m) => (
                <button key={m} onClick={() => setPaymentMethod(m)} className={`rounded border px-4 py-2 text-sm font-bold ${paymentMethod === m ? "border-accent bg-accent text-white" : "border-border text-ink-soft"}`}>{m === "MOCK_CARD" ? "Mock card" : "Cash on delivery"}</button>
              ))}
            </div>
            <label className="mt-4 flex items-center gap-2 text-sm text-ink-soft">
              <input type="checkbox" checked={simulate} onChange={(e) => setSimulate(e.target.checked)} className="accent-[#a33b2e]" />
              Simulate payment failure (demo — shows rollback)
            </label>
          </section>
        </div>

        <aside className="rounded border border-border bg-ground-soft p-5 h-fit">
          <h2 className="font-bold mb-4">Order summary</h2>
          <ul className="space-y-2 text-sm">
            {cart.items.map((i) => (
              <li key={i.itemId} className="flex justify-between gap-2"><span>{i.name} × {i.quantity}</span><Money value={i.lineTotal} /></li>
            ))}
          </ul>
          <div className="border-t border-border mt-4 pt-4 flex justify-between font-bold">Total <Money value={cart.subtotal} className="text-lg" /></div>
          <button onClick={placeOrder} disabled={placing || !selected} className="mt-5 w-full rounded bg-accent px-4 py-3 text-white font-bold uppercase tracking-wider hover:bg-accent-soft hover:text-ink transition disabled:opacity-50">
            {placing ? "Placing order…" : "Place order"}
          </button>
          <p className="mt-3 text-[11px] text-ink-soft">Stock is checked and reduced only after payment succeeds. Cart validation re-runs inside checkout.</p>
        </aside>
      </div>
    </div>
  );
}
