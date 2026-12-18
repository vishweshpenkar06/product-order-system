"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuthStore } from "@/stores/auth";
import { useCart } from "@/hooks/use-cart";

const navLinks = [{ href: "/admin/products", label: "Products" },{ href: "/admin/products/new", label: "New product" },{ href: "/admin/inventory/low-stock", label: "Low stock" }];

function Logo() {
  return (
    <Link href="/" className="flex items-center gap-2.5 shrink-0" aria-label="ShopCore home">
      <span className="flex h-9 w-9 items-center justify-center rounded-sm bg-accent font-display text-lg font-black text-white">S</span>
      <span className="font-display text-[22px] font-extrabold tracking-tight leading-none">
        SHOP<span className="text-accent">CORE</span> <span className="text-ink-soft font-display text-[15px] font-bold">Admin</span>
      </span>
    </Link>
  );
}

export function AppHeader() {
  const { token, user, summary, logout, isAuthenticated, hasRole } = useAuthStore();
  const { cart } = useCart();
  const router = useRouter();
  const signedIn = !!token && isAuthenticated();
  const cartCount = cart?.totalItems ?? 0;

  const handleLogout = () => { logout(); router.push("/auth/login"); };

  const linkCls = "text-[15px] font-medium text-ink-soft transition hover:text-ink";
  const nav = (
    <>
      {navLinks.map((link) => (
        <Link key={link.href} href={link.href} className={linkCls}>
          {link.label}
          {link.href === "/cart" && signedIn && cartCount > 0 && (
            <span className="ml-1.5 inline-flex min-w-5 items-center justify-center rounded-full bg-accent px-1.5 py-0.5 text-[11px] font-bold text-white align-middle">{cartCount}</span>
          )}
        </Link>
      ))}
      {signedIn && hasRole("ADMIN") && (
        <Link href="/admin/products" className="text-[13px] font-bold uppercase tracking-wider text-accent transition hover:text-accent-deep">Admin</Link>
      )}
      {signedIn && hasRole("SUPER_ADMIN") && (
        <Link href="/super-admin/users" className="text-[13px] font-bold uppercase tracking-wider text-accent transition hover:text-accent-deep">Super admin</Link>
      )}
    </>
  );

  return (
    <header className="sticky top-0 z-30 border-b border-border bg-ground/95 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <Logo />
        <nav className="hidden items-center gap-7 md:flex" aria-label="Primary">{nav}</nav>
        <div className="flex items-center gap-3">
          {signedIn ? (
            <>
              <span className="hidden text-sm text-ink-soft lg:block">
                Signed in as <span className="font-semibold text-ink">{user?.name ?? summary?.name}</span>
                {(user ?? summary) && <span className="ml-2 rounded-sm bg-ground-soft px-1.5 py-0.5 text-[10px] font-bold uppercase tracking-wider text-accent">{(user ?? summary)!.role.replace("_", " ")}</span>}
              </span>
              <button onClick={handleLogout} className="rounded border border-border bg-paper px-3.5 py-2 text-sm font-semibold transition hover:border-accent hover:text-accent">
                Sign out
              </button>
            </>
          ) : (
            <Link href="/auth/login" className="rounded bg-ink px-4 py-2 text-sm font-bold text-ground transition hover:bg-accent hover:text-white">
              Sign in
            </Link>
          )}
        </div>
      </div>
      {/* Mobile nav row */}
      <nav className="flex gap-5 overflow-x-auto border-t border-border/70 px-4 py-2.5 md:hidden" aria-label="Mobile">
        {nav}
      </nav>
    </header>
  );
}

export function AppFooter() {
  return (
    <footer className="mt-auto bg-ink text-ground">
      <div className="mx-auto max-w-7xl px-4 pt-14 pb-8 sm:px-6 lg:px-8">
        <div className="font-display text-[13vw] md:text-[84px] font-black leading-none tracking-tight text-ground/15 select-none" aria-hidden="true">
          SHOPCORE
        </div>
        <div className="mt-6 flex flex-col gap-4 border-t border-ground/15 pt-6 text-sm text-ground/70 md:flex-row md:items-center md:justify-between">
          <p>Inventory-safe order processing — stock is locked, checked, and only then sold.</p>
          <div className="flex flex-wrap gap-x-6 gap-y-2">
            <Link href="/categories" className="hover:text-ground">Categories</Link>
            <Link href="/cart" className="hover:text-ground">Cart</Link>
            <Link href="/orders" className="hover:text-ground">Orders</Link>
            <Link href="/auth/login" className="hover:text-ground">Sign in</Link>
          </div>
        </div>
        <p className="mt-6 text-[12px] text-ground/40">Demo build — seeded accounts only, never use real passwords here.</p>
      </div>
    </footer>
  );
}

export function Shell({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex min-h-screen flex-col">
      <AppHeader />
      <main className="flex-grow">{children}</main>
      <AppFooter />
    </div>
  );
}
