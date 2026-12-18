"use client";

import Link from "next/link";
import type { CategoryResponse } from "@/types";

const COLORS: Record<string, string> = {
  Electronics: "#c86a36",
  Books: "#4f7d53",
  "Home & Kitchen": "#8a6d3b",
  Fashion: "#9c4f6d",
};

export default function CategoryGrid({ categories }: { categories: CategoryResponse[] }) {
  return (
    <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
      <h1 className="font-display text-5xl font-black tracking-tight">Shelves</h1>
      <p className="mt-3 mb-10 max-w-xl text-ink-soft">Four aisles, live shelf counts on every product. Pick an aisle to browse what is actually in stock.</p>
      <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
        {categories.map((cat, i) => (
          <Link
            key={cat.id}
            href={`/c/${cat.id}`}
            className="tile-in group overflow-hidden rounded-md border border-border bg-paper transition-all duration-300 hover:-translate-y-1 hover:border-accent"
            style={{ animationDelay: `${i * 80}ms` }}
          >
            <div className="h-24 p-4 flex items-end" style={{ background: COLORS[cat.name] ?? "#6b645c" }}>
              <span className="font-display text-2xl font-black leading-none text-white group-hover:scale-105 origin-left transition-transform">
                {cat.name.split(" ").map((w) => w.charAt(0)).join("")}
              </span>
            </div>
            <div className="p-4">
              <div className="font-display text-lg font-bold leading-tight">{cat.name}</div>
              <p className="mt-1 text-[13px] leading-relaxed text-ink-soft line-clamp-2">
                {cat.description || `Everything on the ${cat.name.toLowerCase()} shelf, with live counts.`}
              </p>
              <span className="mt-3 inline-block text-[12px] font-bold uppercase tracking-wider text-accent underline underline-offset-4">Browse shelf →</span>
            </div>
          </Link>
        ))}
      </div>
    </div>
  );
}
