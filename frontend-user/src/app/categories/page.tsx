import { Suspense } from "react";
import { api } from "@/lib/api";
import type { CategoryResponse } from "@/types";
import { Metadata } from "next";
import CategoryGrid from "@/components/category-grid";

export const metadata: Metadata = {
  title: "Categories — ShopCore",
};

async function fetchCategories(): Promise<CategoryResponse[]> {
  const res = await api.get<CategoryResponse[]>("/categories");
  return res;
}

async function CategoriesInner() {
  const categories = await fetchCategories();
  return <CategoryGrid categories={categories} />;
}

export default function CategoriesPage() {
  return (
    <Suspense fallback={<div className="mx-auto max-w-7xl px-4 py-12 text-ink-soft">Loading categories…</div>}>
      <CategoriesInner />
    </Suspense>
  );
}
