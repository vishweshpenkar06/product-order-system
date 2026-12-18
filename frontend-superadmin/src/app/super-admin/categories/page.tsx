"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import type { CategoryResponse } from "@/types";

export default function SuperAdminCategoriesPage() {
  const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [cats, setCats] = useState<CategoryResponse[]>([]);
  const [name, setName] = useState(""); const [desc, setDesc] = useState("");
  const [edits, setEdits] = useState<Record<number, { name: string; description: string }>>({});
  const [error, setError] = useState(""); const [msg, setMsg] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("SUPER_ADMIN")) { router.push("/"); return null; }

  async function load() { try { setCats(await api.get<CategoryResponse[]>("/categories")); } catch (e: any) { setError(e?.message || "Failed"); } }
  useEffect(() => { load(); }, []);

  async function create(e: React.FormEvent) {
    e.preventDefault(); setError(""); setMsg("");
    try { await api.post("/super-admin/categories", { name, description: desc || undefined }); setName(""); setDesc(""); setMsg("Category created"); load(); }
    catch (err: any) { setError(err?.message || "Create failed"); }
  }
  async function save(c: CategoryResponse) {
    const e = edits[c.id]; if (!e) return; setError(""); setMsg("");
    try { await api.put(`/super-admin/categories/${c.id}`, { name: e.name, description: e.description || undefined }); setMsg("Saved"); load(); }
    catch (err: any) { setError(err?.message || "Save failed"); }
  }
  async function remove(c: CategoryResponse) {
    if (!confirm(`Delete category "${c.name}"? This fails if it still has products.`)) return;
    setError(""); setMsg("");
    try { await api.del(`/super-admin/categories/${c.id}`); setMsg("Deleted"); load(); }
    catch (err: any) { setError(err?.message || "Delete failed"); }
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-12">
      <Link href="/super-admin/users" className="text-[12px] font-medium uppercase tracking-wider text-accent underline">← Users</Link>
      <h1 className="text-4xl font-bold tracking-tight mt-4 mb-8">Categories</h1>
      {msg && <div className="mb-4 p-3 rounded border border-stock-ok bg-stock-ok-soft text-stock-ok text-sm">{msg}</div>}
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      <form onSubmit={create} className="rounded border border-border bg-ground-soft p-5 mb-8 space-y-3">
        <h2 className="font-bold">New category</h2>
        <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Name" className="w-full rounded border border-border px-3 py-2 bg-ground" />
        <input value={desc} onChange={(e) => setDesc(e.target.value)} placeholder="Description (optional)" className="w-full rounded border border-border px-3 py-2 bg-ground" />
        <button className="rounded bg-accent px-4 py-2 text-white font-bold text-sm">Create</button>
      </form>
      <div className="space-y-3">
        {cats.map((c) => {
          const e = edits[c.id] ?? { name: c.name, description: c.description ?? "" };
          return (
            <div key={c.id} className="rounded border border-border bg-ground p-4 flex flex-col sm:flex-row gap-3 sm:items-center">
              <input value={e.name} onChange={(ev) => setEdits({ ...edits, [c.id]: { ...e, name: ev.target.value } })} className="flex-1 rounded border border-border px-3 py-2 bg-ground-soft" />
              <input value={e.description} onChange={(ev) => setEdits({ ...edits, [c.id]: { ...e, description: ev.target.value } })} placeholder="Description" className="flex-1 rounded border border-border px-3 py-2 bg-ground-soft" />
              <button onClick={() => save(c)} className="rounded border border-accent px-3 py-1.5 text-accent font-bold text-sm">Save</button>
              <button onClick={() => remove(c)} className="rounded border border-stock-zero px-3 py-1.5 text-stock-zero font-bold text-sm">Delete</button>
            </div>
          );
        })}
      </div>
    </div>
  );
}
