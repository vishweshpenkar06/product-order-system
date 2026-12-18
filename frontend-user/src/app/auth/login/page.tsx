"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth";

const REQUIRED = "USER";
const DEMO = { label: "Shopper demo", email: "user@shopcore.com", password: "User@1234" };
const ACCEPTS = ["USER"]; // roles allowed into this portal
const PORTALS = [["Store (USER)", 3101], ["Admin (ADMIN)", 3102], ["Control (SUPER_ADMIN)", 3103]];

export default function LoginPage() {
  const router = useRouter();
  const { login, logout, isAuthenticated } = useAuthStore();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  async function doLogin(e: string, p: string) {
    setError(""); setLoading(true);
    try {
      await login(e, p);
      const st = useAuthStore.getState();
      const role = (st.user ?? st.summary)?.role;
      if (!role || !ACCEPTS.includes(role)) {
        logout();
        throw new Error(`Signed in as ${role ?? "unknown"} — this portal is for ${REQUIRED} only. Signed back out.`);
      }
      router.push("/");
    } catch (err: any) { setError(err?.message || "Login failed"); }
    finally { setLoading(false); }
  }

  if (isAuthenticated() && (useAuthStore.getState().user ?? useAuthStore.getState().summary) && ACCEPTS.includes((useAuthStore.getState().user ?? useAuthStore.getState().summary)!.role)) router.push("/");

  const inputCls = "w-full rounded border border-border bg-ground px-3.5 py-2.5 text-ink transition focus:border-accent";
  return (
    <div className="mx-auto w-full max-w-md px-4 py-14">
      <div className="rounded-md border border-border bg-paper p-7 sm:p-9">
        <div className="text-[11px] font-bold uppercase tracking-[0.18em] text-accent">ShopCore Store portal</div>
        <h1 className="mt-1 font-display text-4xl font-black tracking-tight">Sign in</h1>
        <p className="mt-2 text-[15px] text-ink-soft">Shop the shelves, fill a cart, check out with live stock.</p>

        <button type="button" onClick={() => doLogin(DEMO.email, DEMO.password)} disabled={loading}
          className="mt-6 w-full rounded bg-ink px-4 py-3 font-display text-sm font-bold uppercase tracking-wide text-ground transition hover:bg-accent disabled:opacity-50">
          {DEMO.label} — one tap
        </button>
        <div className="my-5 flex items-center gap-3 text-[11px] font-bold uppercase tracking-wider text-ink-soft">
          <span className="h-px flex-1 bg-border" /> or with email <span className="h-px flex-1 bg-border" />
        </div>
        {error && <div className="mb-5 rounded border border-stock-zero bg-stock-zero-soft p-3 text-sm font-medium text-stock-zero">{error}</div>}
        <form onSubmit={(ev) => { ev.preventDefault(); doLogin(email, password); }} className="space-y-4">
          <div>
            <label htmlFor="email" className="mb-1.5 block text-sm font-semibold">Email</label>
            <input id="email" type="email" required autoComplete="email" className={inputCls} value={email} onChange={(ev) => setEmail(ev.target.value)} />
          </div>
          <div>
            <label htmlFor="password" className="mb-1.5 block text-sm font-semibold">Password</label>
            <input id="password" type="password" required minLength={8} autoComplete="current-password" className={inputCls} value={password} onChange={(ev) => setPassword(ev.target.value)} />
          </div>
          <button type="submit" disabled={loading} className="w-full rounded bg-accent py-3 font-display text-[15px] font-bold uppercase tracking-wide text-white transition hover:bg-accent-deep disabled:opacity-50">
            {loading ? "Signing in…" : "Sign in"}
          </button>
        </form>
        <p className="mt-6 text-center text-sm text-ink-soft">New shopper? <Link href="/auth/register" className="font-bold text-accent underline underline-offset-4">Create an account</Link></p>
        <div className="mt-7 border-t border-border pt-4">
          <div className="text-[11px] font-bold uppercase tracking-wider text-ink-soft">Other portals</div>
          <div className="mt-2 flex flex-wrap gap-2">
            {PORTALS.map(([label, port]) => (
              <a key={port} href={`http://localhost:${port}`} className="rounded border border-border bg-paper px-3 py-1.5 text-[13px] font-bold transition hover:border-accent hover:text-accent">{label} :{port}</a>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
