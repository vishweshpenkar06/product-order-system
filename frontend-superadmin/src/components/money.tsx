export function formatMoney(value: number | null | undefined): string {
  const n = value == null ? 0 : value;
  return "₹" + n.toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

export function Money({
  value,
  className,
}: { value: number | null | undefined; className?: string }) {
  return (
    <span className={["tabular-nums whitespace-nowrap", className].filter(Boolean).join(" ")}>
      {formatMoney(value)}
    </span>
  );
}

export function StockBadge({
  quantity,
  className,
}: { quantity: number; className?: string }) {
  const tone =
    quantity <= 0 ? "text-stock-zero" : quantity <= 5 ? "text-stock-low" : "text-stock-ok";
  const dot =
    quantity <= 0 ? "bg-stock-zero" : quantity <= 5 ? "bg-stock-low" : "bg-stock-ok";
  const label =
    quantity <= 0 ? "Out of stock" : quantity <= 5 ? `Low stock — ${quantity} left` : `${quantity} in stock`;
  return (
    <span className={["inline-flex items-center gap-1.5 text-[12px] font-semibold", tone, className].filter(Boolean).join(" ")}>
      <span className={["h-2 w-2 rounded-full shrink-0", dot].join(" ")} />
      {label}
    </span>
  );
}
