"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth";

export default function RegisterPage() {
  const router = useRouter();
  const { register, isAuthenticated } = useAuthStore();
  const [data, setData] = useState({
    name: "",
    email: "",
    password: "",
    phone: "",
  });
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(false);

  if (isAuthenticated()) router.push("/");

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError("");
    setFieldErrors({});
    setLoading(true);
    try {
      await register(data);
      router.push("/");
    } catch (err: any) {
      if (err?.fieldErrors?.length) {
        const m: Record<string, string> = {};
        err.fieldErrors.forEach((f: { field: string; message: string }) => {
          m[f.field] = f.message;
        });
        setFieldErrors(m);
      } else {
        setError(err?.message || "Registration failed");
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <>
      <div className="mx-auto w-full max-w-md px-4 py-14"><div className="rounded-md border border-border bg-paper p-7 sm:p-9">
        <div className="text-center mb-8">
          <h1 className="text-3xl font-bold tracking-tight">Create account</h1>
          <p className="mt-2 text-ink-soft">
            New accounts are created with the shopper (USER) role.
          </p>
        </div>
        {error && (
          <div className="mb-6 p-3 rounded border border-stock-zero bg-stock-zero-soft text-stock-zero text-sm">
            {error}
          </div>
        )}
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-ink-soft mb-1">
              Full name
            </label>
            <input
              type="text"
              required
              className={`w-full rounded border px-3 py-2 text-ink focus:border-accent focus:outline-none transition ${
                fieldErrors.name ? "border-stock-zero" : ""
              }`}
              value={data.name}
              onChange={(e) => setData({ ...data, name: e.target.value })}
            />
            {fieldErrors.name && (
              <p className="mt-1 text-[11px] text-stock-zero">{fieldErrors.name}</p>
            )}
          </div>
          <div>
            <label className="block text-sm font-medium text-ink-soft mb-1">
              Email
            </label>
            <input
              type="email"
              required
              className={`w-full rounded border px-3 py-2 text-ink focus:border-accent focus:outline-none transition ${
                fieldErrors.email ? "border-stock-zero" : ""
              }`}
              value={data.email}
              onChange={(e) => setData({ ...data, email: e.target.value })}
            />
            {fieldErrors.email && (
              <p className="mt-1 text-[11px] text-stock-zero">{fieldErrors.email}</p>
            )}
          </div>
          <div>
            <label className="block text-sm font-medium text-ink-soft mb-1">
              Password (8+ chars, a letter and a digit)
            </label>
            <input
              type="password"
              required
              minLength={8}
              className={`w-full rounded border px-3 py-2 text-ink focus:border-accent focus:outline-none transition ${
                fieldErrors.password ? "border-stock-zero" : ""
              }`}
              value={data.password}
              onChange={(e) => setData({ ...data, password: e.target.value })}
            />
            {fieldErrors.password && (
              <p className="mt-1 text-[11px] text-stock-zero">{fieldErrors.password}</p>
            )}
          </div>
          <div>
            <label className="block text-sm font-medium text-ink-soft mb-1">
              Phone (optional)
            </label>
            <input
              type="tel"
              className={`w-full rounded border px-3 py-2 text-ink focus:border-accent focus:outline-none transition ${
                fieldErrors.phone ? "border-stock-zero" : ""
              }`}
              value={data.phone}
              onChange={(e) => setData({ ...data, phone: e.target.value })}
            />
            {fieldErrors.phone && (
              <p className="mt-1 text-[11px] text-stock-zero">{fieldErrors.phone}</p>
            )}
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full rounded bg-accent px-4 py-2 text-white font-medium hover:bg-accent-soft hover:text-ink transition disabled:opacity-50"
          >
            {loading ? "Creating account…" : "Create account"}
          </button>
          <p className="mt-6 text-center text-sm text-ink-soft">
            Already have an account?{" "}
            <Link href="/auth/login" className="text-accent font-medium underline">
              Sign in
            </Link>
          </p>
        </form>
      </div></div>
    </>
  );
}
