"use client";

import { Suspense, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import Link from "next/link";
import { api } from "@/lib/api";
import { StockTile } from "@/components/stock-tile";
import { StockBadge, Money } from "@/components/money";
import { useAuthStore } from "@/stores/auth";
import type { ProductResponse } from "@/types";

function ProductPageInner() {
  const params = useParams();
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();
  const [product, setProduct] = useState<ProductResponse | null>(null);
  const [qty, setQty] = useState(1);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [adding, setAdding] = useState(false);

  useEffect(() => {
    const id = params.id ? Number(params.id) : NaN;
    api.get<ProductResponse>(`/products/${id}`)
      .then((p) => setProduct(p))
      .catch((e: any) => setError(e?.message || "Product not found"))
      .finally(() => setLoading(false));
  }, [params.id]);

  if (loading)
    return (
      <div className="mx-auto max-w-7xl px-4 py-12 text-center text-ink-soft">
        Loading product…
      </div>
    );
  if (!product) {
    return (
      <div className="mx-auto max-w-7xl px-4 py-12">
        <div className="max-w-md mx-auto rounded border border-stock-zero bg-stock-zero-soft p-8 text-center">
          <h2 className="text-2xl font-bold text-stock-zero">Not found</h2>
          <p className="mt-2 text-ink-soft">
            {error || "Product does not exist."}
          </p>
          <p className="mt-6">
            <Link
              href="/categories"
              className="text-accent font-medium underline"
            >
              Browse categories
            </Link>
          </p>
        </div>
      </div>
    );
  }

  const disabled = !product.enabled || product.availableQuantity <= 0;
  const maxQty = Math.min(100, product.availableQuantity);

  async function addToCart(id: number, quantity: number) {
    if (!isAuthenticated()) {
      router.push("/auth/login");
      return;
    }
    setError("");
    setAdding(true);
    try {
      await api.post("/cart/items", { productId: id, quantity });
      router.push("/cart");
    } catch (e: any) {
      setError(e?.message || "Could not add to cart");
    } finally {
      setAdding(false);
    }
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      <Link
        href="/categories"
        className="inline-block mb-6 text-[12px] font-medium uppercase tracking-wider text-accent underline"
      >
        ← Back to categories
      </Link>
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-12">
        <div className="lg:col-span-5">
          <StockTile
            product={product}
            variant="featured"
            onAdd={(id) => addToCart(id, qty)}
          />
        </div>
        <div className="lg:col-span-7 flex flex-col">
          <div>
            <span className="text-[11px] font-medium uppercase tracking-wider text-ink-soft">
              {product.categoryName}
            </span>
            <h1 className="font-display text-5xl font-black tracking-tight mt-1 mb-4 leading-[1.02]">
              {product.name}
            </h1>
            <div className="flex items-baseline gap-3 mb-6">
              <Money value={product.price} className="text-3xl font-bold" />
            </div>
            <StockBadge quantity={product.availableQuantity} />
          </div>

          {!disabled && (
            <form onSubmit={(e) => { e.preventDefault(); addToCart(product.id, qty); }} className="mt-8 flex flex-col gap-4 rounded-md border border-border bg-paper p-5">
              <div className="flex items-center gap-3">
                <label className="text-sm font-medium text-ink-soft">
                  Quantity
                </label>
                <input
                  type="number"
                  min="1"
                  max={maxQty}
                  value={qty}
                  onChange={(e) =>
                    setQty(Math.max(1, Math.min(maxQty, Number(e.target.value) || 1)))
                  }
                  className="w-20 rounded border border-border px-3 py-2 text-ink text-center"
                />
                <span className="text-[12px] text-ink-soft">max {maxQty}</span>
              </div>
              <button
                type="submit"
                disabled={adding}
                className="rounded bg-accent px-6 py-3 text-white font-bold uppercase tracking-wider hover:bg-accent-soft hover:text-ink transition disabled:opacity-50"
              >
                {adding ? "Adding…" : "Add to cart"}
              </button>
            </form>
          )}
          {disabled && (
            <div className="mt-8 rounded-md border border-stock-zero bg-stock-zero-soft p-5 text-stock-zero text-sm font-semibold">
              {product.availableQuantity <= 0
                ? "This product is out of stock."
                : "This product is currently disabled."}
            </div>
          )}
          {product.description && (
            <div className="mt-10">
              <h2 className="text-lg font-bold mb-2">About</h2>
              <p className="text-ink-soft leading-relaxed">
                {product.description}
              </p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

export default function ProductPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-5xl px-4 py-12 text-center text-ink-soft">Loading…</div>}>
      <ProductPageInner />
    </Suspense>
  );
}
