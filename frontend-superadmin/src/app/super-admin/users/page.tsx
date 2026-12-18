"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/auth";
import type { PageResponse, RoleName, UserResponse } from "@/types";

export default function SuperAdminUsersPage() {
  const router = useRouter();
  const { hasRole, isAuthenticated } = useAuthStore();
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [page, setPage] = useState(0); const [last, setLast] = useState(true);
  const [role, setRole] = useState(""); const [enabled, setEnabled] = useState(""); const [q, setQ] = useState("");
  const [loading, setLoading] = useState(true); const [error, setError] = useState(""); const [msg, setMsg] = useState("");
  if (!isAuthenticated()) { router.push("/auth/login"); return null; }
  if (!hasRole("SUPER_ADMIN")) { router.push("/"); return null; }

  async function load(p: number, r = role, en = enabled, qq = q) {
    setLoading(true); setError("");
    try {
      const params = new URLSearchParams({ page: String(p), size: "15", sort: "id,asc" });
      if (r) params.set("role", r); if (en) params.set("enabled", en); if (qq) params.set("q", qq);
      const res = await api.get<PageResponse<UserResponse>>(`/super-admin/users?${params}`);
      setUsers(p === 0 ? res.content : (prev) => [...prev, ...res.content]); setPage(p); setLast(res.last);
    } catch (e: any) { setError(e?.message || "Failed to load users"); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(0); }, [role, enabled]);

  async function changeRole(u: UserResponse, r: RoleName) {
    setError(""); setMsg("");
    try { const upd = await api.patch<UserResponse>(`/super-admin/users/${u.id}/role`, { role: r }); setUsers((prev) => prev.map((x) => x.id === u.id ? upd : x)); setMsg(`${u.email} is now ${r}`); }
    catch (e: any) { setError(e?.message || "Role change failed"); }
  }
  async function toggleStatus(u: UserResponse) {
    setError(""); setMsg("");
    try { const upd = await api.patch<UserResponse>(`/super-admin/users/${u.id}/status`, { enabled: !u.enabled }); setUsers((prev) => prev.map((x) => x.id === u.id ? upd : x)); setMsg(`${u.email} ${upd.enabled ? "enabled" : "disabled"}`); }
    catch (e: any) { setError(e?.message || "Status change failed"); }
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-12">
      <div className="flex flex-wrap items-end justify-between gap-4 mb-6">
        <h1 className="text-4xl font-bold tracking-tight">Users</h1>
        <div className="flex gap-2 text-sm">
          <Link href="/super-admin/categories" className="rounded border border-border px-4 py-2 hover:bg-ground-soft">Categories</Link>
          <Link href="/super-admin/orders" className="rounded border border-border px-4 py-2 hover:bg-ground-soft">All orders</Link>
        </div>
      </div>
      <div className="flex flex-wrap gap-3 mb-6">
        <select value={role} onChange={(e) => setRole(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground"><option value="">All roles</option><option>USER</option><option>ADMIN</option><option>SUPER_ADMIN</option></select>
        <select value={enabled} onChange={(e) => setEnabled(e.target.value)} className="rounded border border-border px-3 py-2 bg-ground"><option value="">Any status</option><option value="true">Enabled</option><option value="false">Disabled</option></select>
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search name or email…" className="rounded border border-border px-3 py-2 bg-ground" />
        <button onClick={() => load(0)} className="rounded border border-border px-4 py-2 hover:bg-ground-soft">Search</button>
      </div>
      {msg && <div className="mb-4 p-3 rounded border border-stock-ok bg-stock-ok-soft text-stock-ok text-sm">{msg}</div>}
      {error && <div className="mb-4 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">{error}</div>}
      <div className="rounded border border-border overflow-hidden">
        <table className="w-full text-left">
          <thead><tr className="border-b border-border bg-ground-soft"><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">User</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Role</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Status</th><th className="py-3 px-4 text-[11px] uppercase tracking-wider text-ink-soft">Joined</th><th className="py-3 px-4" /></tr></thead>
          <tbody className="divide-y divide-border bg-ground">
            {users.map((u) => (
              <tr key={u.id} className="hover:bg-ground-soft">
                <td className="py-3 px-4"><div className="font-medium">{u.name}</div><div className="text-[11px] text-ink-soft">{u.email}{u.phone ? ` · ${u.phone}` : ""}</div></td>
                <td className="py-3 px-4"><select value={u.role} onChange={(e) => changeRole(u, e.target.value as RoleName)} className="rounded border border-border px-2 py-1 bg-ground text-sm"><option>USER</option><option>ADMIN</option><option>SUPER_ADMIN</option></select></td>
                <td className="py-3 px-4 text-sm">{u.enabled ? <span className="text-stock-ok font-bold">Enabled</span> : <span className="text-stock-zero font-bold">Disabled</span>}</td>
                <td className="py-3 px-4 text-sm text-ink-soft">{new Date(u.createdAt).toLocaleDateString()}</td>
                <td className="py-3 px-4 text-right"><button onClick={() => toggleStatus(u)} className={`rounded border px-3 py-1 text-sm font-bold ${u.enabled ? "border-stock-zero text-stock-zero" : "border-stock-ok text-stock-ok"}`}>{u.enabled ? "Disable" : "Enable"}</button></td>
              </tr>
            ))}
          </tbody>
        </table>
        {loading && <p className="p-4 text-ink-soft">Loading…</p>}
        {!loading && users.length === 0 && <p className="p-8 text-center text-ink-soft">No users match.</p>}
      </div>
      {!last && <button onClick={() => load(page + 1)} className="mt-4 rounded border border-border px-4 py-2">Load more</button>}
      <p className="mt-4 text-[11px] text-ink-soft">You cannot demote or disable yourself, and the last super admin is protected (backend enforces this).</p>
    </div>
  );
}
