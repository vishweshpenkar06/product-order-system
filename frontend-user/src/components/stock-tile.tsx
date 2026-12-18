"use client";

import { formatMoney } from "./money";

const CATEGORY_COLORS: Record<string, { field: string; ink: string; soft: string }> = {
  Electronics: { field: "#c86a36", ink: "#fff7ee", soft: "#f3e2d2" },
  Books: { field: "#4f7d53", ink: "#f2f8ee", soft: "#e3efe0" },
  "Home & Kitchen": { field: "#8a6d3b", ink: "#fdf6e3", soft: "#efe3c5" },
  Fashion: { field: "#9c4f6d", ink: "#fbeef3", soft: "#f6e0e8" },
};

function colorFor(name: string | null | undefined) {
  return CATEGORY_COLORS[(name ?? "").trim()] ?? { field: "#6b645c", ink: "#fffdf7", soft: "#e9e2d5" };
}

/** Segmented stock bar: 10 segments; filled = min(quantity,10) scaled, colour by level. */
export function StockBar({ quantity, max = 10 }: { quantity: number; max?: number }) {
  const filled = Math.max(0, Math.min(max, quantity));
  const tone = quantity <= 0 ? "var(--stock-zero)" : quantity <= 5 ? "var(--stock-low)" : "var(--stock-ok)";
  return (
    <div className="flex gap-[3px]" aria-hidden="true">
      {Array.from({ length: max }).map((_, i) => (
        <span key={i} className="h-[5px] flex-1 rounded-full" style={{ background: i < filled ? tone : "rgba(26,23,22,0.14)" }} />
      ))}
    </div>
  );
}

interface StockTileProps {
  product: {
    id: number;
    name: string;
    sku: string;
    price: number;
    categoryName: string;
    enabled: boolean;
    inStock: boolean;
    availableQuantity: number;
    description?: string | null;
  };
  variant?: "grid" | "featured";
  onAdd?: (id: number) => void;
  animationDelay?: number;
}

export function StockTile({ product, variant = "grid", onAdd, animationDelay }: StockTileProps) {
  const { field, ink, soft } = colorFor(product.categoryName);
  const featured = variant === "featured";
  const out = product.availableQuantity <= 0 || !product.enabled;

  return (
    <article
      className={[
        "tile-in group flex flex-col overflow-hidden rounded-md border border-border bg-paper transition-all duration-300 hover:-translate-y-1 hover:border-accent",
        featured ? "h-full" : "",
      ].filter(Boolean).join(" ")}
      style={{ animationDelay: animationDelay != null ? `${animationDelay}ms` : undefined, boxShadow: "none" }}
    >
      {/* Drawn colour field — API has no product images */}
      <div className="relative overflow-hidden" style={{ background: field, minHeight: featured ? 300 : 150 }}>
        <span
          className="absolute right-3 top-3 text-[10px] font-bold uppercase tracking-[0.18em]"
          style={{ color: ink, opacity: 0.85 }}
        >
          {product.categoryName}
        </span>
        <div className="absolute inset-x-4 bottom-3">
          <div className="font-display font-black leading-none tracking-tight transition-transform duration-300 group-hover:scale-[1.03] origin-left"
            style={{ color: ink, fontSize: featured ? 64 : 40 }}>
            {product.sku}
          </div>
          <div className="mt-2 text-[11px] font-semibold uppercase tracking-wider" style={{ color: ink, opacity: 0.8 }}>
            {product.name.split(" ").slice(0, 3).join(" ")}
          </div>
        </div>
        {out && (
          <span className="absolute left-3 top-3 rounded-sm bg-[var(--stock-zero)] px-2 py-1 text-[10px] font-bold uppercase tracking-wider text-white">
            {product.availableQuantity <= 0 ? "Out of stock" : "Unavailable"}
          </span>
        )}
      </div>

      <div className="flex flex-1 flex-col p-4">
        <div className="flex items-start justify-between gap-3">
          <h3 className={`font-bold leading-snug ${featured ? "text-2xl" : "text-[17px]"} line-clamp-2`}>{product.name}</h3>
        </div>
        <p className="mt-1 text-[13px] leading-relaxed text-ink-soft line-clamp-2 min-h-[2.6em]">
          {product.description || "No description yet — the facts are in the name, price and shelf count."}
        </p>

        <div className="mt-3">
          <StockBar quantity={product.availableQuantity} />
          <div className="mt-1.5 flex items-center justify-between text-[12px]">
            <span className={product.availableQuantity <= 0 ? "font-semibold text-stock-zero" : product.availableQuantity <= 5 ? "font-semibold text-stock-low" : "font-semibold text-stock-ok"}>
              {product.availableQuantity <= 0 ? "Out of stock" : `${product.availableQuantity} on the shelf`}
            </span>
            <span className="text-ink-soft">{product.sku}</span>
          </div>
        </div>

        <div className="mt-auto flex items-end justify-between gap-3 pt-4">
          <div>
            <div className="text-[10px] font-bold uppercase tracking-wider text-ink-soft">Price</div>
            <div className="font-display text-[22px] font-extrabold tabular-nums leading-none">{formatMoney(product.price)}</div>
          </div>
          {onAdd && !out && (
            <button
              onClick={(e) => { e.preventDefault(); onAdd(product.id); }}
              className="rounded bg-accent px-4 py-2 text-[12px] font-bold uppercase tracking-wider text-white transition hover:bg-accent-deep"
            >
              Add
            </button>
          )}
          {onAdd && out && (
            <span className="rounded border border-border bg-ground-soft px-3 py-2 text-[11px] font-bold uppercase tracking-wider text-ink-soft">Waitlist</span>
          )}
        </div>
      </div>
      <div className="h-1 w-full" style={{ background: soft }} />
    </article>
  );
}
