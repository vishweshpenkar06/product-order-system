"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { StockTile } from "@/components/stock-tile";
import { StockBadge, Money } from "@/components/money";
import { useAuthStore } from "@/stores/auth";
import { useCartStore } from "@/stores/cart";
import type { CartResponse, CartIssue } from "@/types";

export default function CartPage() {
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();
  const [cart, setCart] = useState<CartResponse | null>(null);
  const [validation, setValidation] = useState<{ valid: boolean; issues: CartIssue[] } | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  if (!isAuthenticated()) {
    router.push("/auth/login");
    return null;
  }

  useEffect(() => {
    loadCart();
  }, []);

  async function loadCart() {
    setLoading(true);
    try {
      const [c, v] = await Promise.all([
        api.get<CartResponse>("/cart"),
        api.post<{ valid: boolean; issues: CartIssue[] }>("/cart/validate"),
      ]);
      setCart(c);
      useCartStore.getState().setCart(c);
      setValidation(v);
    } catch (e: any) {
      setError(e?.message || "Failed to load cart");
    } finally {
      setLoading(false);
    }
  }

  async function updateQty(itemId: number, quantity: number) {
    setLoading(true);
    try {
      await api.put(`/cart/items/${itemId}`, { quantity });
      await loadCart();
    } catch (e: any) {
      setError(e?.message || "Could not update quantity");
    } finally {
      setLoading(false);
    }
  }

  async function removeItem(itemId: number) {
    setLoading(true);
    try {
      await api.del(`/cart/items/${itemId}`);
      await loadCart();
    } catch (e: any) {
      setError(e?.message || "Could not remove item");
    } finally {
      setLoading(false);
    }
  }

  async function clearCart() {
    if (!window.confirm("Clear the entire cart?")) return;
    setLoading(true);
    try {
      await api.del("/cart");
      await loadCart();
    } catch (e: any) {
      setError(e?.message || "Could not clear cart");
    } finally {
      setLoading(false);
    }
  }

  const blocking = validation?.issues.filter((i) => i.blocking) ?? [];
  const warnings = validation?.issues.filter((i) => !i.blocking) ?? [];
  const canCheckout = (cart?.items?.length ?? 0) > 0 && blocking.length === 0;

  if (loading)
    return (
      <div className="mx-auto max-w-7xl px-4 py-12">
        <div className="skeleton mb-6 h-10 w-48" />
        <div className="space-y-3">
          {[0,1,2].map(i => <div key={i} className="skeleton h-24 w-full rounded-md" />)}
        </div>
      </div>
    );

  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      {error && (
        <div className="mb-6 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">
          {error}
        </div>
      )}
      {!cart || cart.items.length === 0 ? (
        <div className="max-w-md mx-auto py-20 text-center">
          <div className="font-display text-8xl font-black text-ink/10" aria-hidden="true">0</div>
          <h2 className="text-2xl font-bold mb-2">Your cart is empty</h2>
          <p className="mb-8 text-ink-soft">Add some products to get started.</p>
          <Link href="/categories" className="rounded bg-accent px-6 py-3 text-white font-bold uppercase tracking-wider hover:bg-accent-soft transition">
            Browse products
          </Link>
        </div>
      ) : (
        <>
          <div className="flex flex-col lg:flex-row lg:items-start justify-between gap-8 mb-10">
            <div>
              <h1 className="text-4xl font-bold tracking-tight">Your cart</h1>
              <p className="mt-2 text-ink-soft">
                {cart?.items.length ?? 0} line item(s)
              </p>
            </div>
            <div className="flex items-end gap-3">
              <button
                onClick={clearCart}
                disabled={loading}
                className="rounded border border-border px-4 py-2 text-ink-soft hover:bg-stock-zero-soft hover:text-stock-zero transition disabled:opacity-50"
              >
                Clear cart
              </button>
              <button
                onClick={() => router.push("/checkout")}
                disabled={loading || !canCheckout}
                className="rounded bg-accent px-6 py-3 text-white font-bold uppercase tracking-wider hover:bg-accent-soft hover:text-ink transition disabled:opacity-50"
              >
                {loading ? "Checking out…" : "Proceed to checkout"}
              </button>
            </div>
          </div>

          {blocking.length > 0 && (
            <div className="mb-8 p-4 rounded border border-stock-zero bg-stock-zero-soft">
              <h3 className="font-bold text-stock-zero mb-2">Cart can&rsquo;t be checked out</h3>
              <ul className="list-disc pl-5 text-sm text-stock-zero space-y-1">
                {blocking.map((i) => (
                  <li key={i.productId ?? i.type}>
                    {i.productName ?? i.type}:
                    {i.type === "INSUFFICIENT_STOCK"
                      ? `only ${i.available} left, you asked for ${i.requested}`
                      : i.type === "PRODUCT_DISABLED"
                      ? "is disabled"
                      : i.type === "PRODUCT_NOT_FOUND"
                      ? "no longer exists"
                      : "blocking issue"}
                  </li>
                ))}
              </ul>
            </div>
          )}
          {warnings.length > 0 && (
            <div className="mb-8 p-4 rounded border border-accent bg-accent-soft text-ink">
              <h3 className="font-bold text-ink mb-2">Heads up</h3>
              <ul className="list-disc pl-5 text-sm text-ink-soft space-y-1">
                {warnings.map((i) => (
                  <li key={i.productId ?? i.type}>
                    {i.productName ?? i.type} price changed from{" "}
                    {i.oldPrice != null ? i.oldPrice.toFixed(2) : "—"}
                    to{" "}
                    {i.newPrice != null ? i.newPrice.toFixed(2) : "—"} &mdash;
                    checkout will charge the current price.
                  </li>
                ))}
              </ul>
            </div>
          )}

          <div className="rounded border border-border bg-ground overflow-hidden">
            <table className="w-full text-left">
              <thead>
                <tr className="border-b border-border">
                  <th className="py-4 px-6 text-[11px] font-bold uppercase tracking-wider text-ink-soft">Product</th>
                  <th className="py-4 px-6 text-[11px] font-bold uppercase tracking-wider text-ink-soft text-right">Unit price</th>
                  <th className="py-4 px-6 text-[11px] font-bold uppercase tracking-wider text-ink-soft text-right">Qty</th>
                  <th className="py-4 px-6 text-[11px] font-bold uppercase tracking-wider text-ink-soft text-right">Line total</th>
                  <th className="py-4 px-6 text-[11px] font-bold uppercase tracking-wider text-ink-soft text-right">Available</th>
                  <th className="py-4 px-6 text-[11px] font-bold uppercase tracking-wider text-ink-soft">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {cart.items.map((item) => (
                  <tr key={item.itemId} className="hover:bg-ground-soft transition">
                    <td className="py-4 px-6">
                      <div className="flex items-center gap-4">
                        <div
                          className="h-16 w-16 rounded border border-border overflow-hidden"
                          style={{ backgroundColor: "#e7dcc9" }}
                        >
                          <span className="text-[10px] font-bold text-ink-soft flex items-center justify-center h-full w-full">
                            {item.name.charAt(0).toUpperCase()}
                          </span>
                        </div>
                        <div>
                          <div className="font-medium">{item.name}</div>
                          <div className="text-[11px] text-ink-soft">SKU {item.productId}</div>
                        </div>
                      </div>
                    </td>
                    <td className="py-4 px-6 text-right">
                      <Money value={item.unitPrice} />
                    </td>
                    <td className="py-4 px-6 text-right">
                      <div className="flex items-center justify-end gap-1.5">
                        <button type="button" aria-label="Decrease quantity" disabled={item.quantity <= 1}
                          onClick={() => updateQty(item.itemId, item.quantity - 1)}
                          className="flex h-9 w-9 items-center justify-center rounded border border-border bg-paper font-bold transition hover:border-accent hover:text-accent disabled:opacity-40">−</button>
                        <input
                          type="number"
                          min="1"
                          max={100}
                          value={item.quantity}
                          onChange={(e) =>
                            updateQty(item.itemId, Math.max(1, Math.min(100, Number(e.target.value) || 1)))
                          }
                          className="w-16 rounded border border-border bg-paper px-2 py-2 text-center font-semibold"
                        />
                        <button type="button" aria-label="Increase quantity" disabled={item.quantity >= 100}
                          onClick={() => updateQty(item.itemId, item.quantity + 1)}
                          className="flex h-9 w-9 items-center justify-center rounded border border-border bg-paper font-bold transition hover:border-accent hover:text-accent disabled:opacity-40">+</button>
                      </div>
                    </td>
                    <td className="py-4 px-6 text-right">
                      <Money value={item.lineTotal} className="font-medium" />
                    </td>
                    <td className="py-4 px-6 text-right">
                      <StockBadge quantity={item.availableQuantity} />
                    </td>
                    <td className="py-4 px-6 text-right">
                      <button
                        onClick={() => removeItem(item.itemId)}
                        className="text-[11px] text-stock-zero underline underline-offset-4 hover:text-stock-zero"
                      >
                        Remove
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr className="border-t border-border">
                  <td colSpan={5} className="py-6 px-6 text-right">
                    <div className="font-bold text-lg">Subtotal</div>
                  </td>
                  <td className="py-6 px-6 text-right">
                    <Money value={cart.subtotal} className="text-xl font-bold" />
                  </td>
                </tr>
              </tfoot>
            </table>
          </div>
        </>
      )}
    </div>
  );
}

import Link from "next/link";
