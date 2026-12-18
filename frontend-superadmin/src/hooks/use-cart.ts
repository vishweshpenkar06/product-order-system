"use client";

import { useEffect } from "react";
import { useCartStore } from "@/stores/cart";
import { useAuthStore } from "@/stores/auth";

/** Shared cart state (Zustand) so header badge, tiles and cart page stay in sync. */
export function useCart() {
  const cart = useCartStore((s) => s.cart);
  const loading = useCartStore((s) => s.loading);
  const fetchCart = useCartStore((s) => s.fetchCart);
  const token = useAuthStore((s) => s.token);

  useEffect(() => {
    if (token) fetchCart();
    else useCartStore.getState().setCart(null);
  }, [token, fetchCart]);

  return { cart, loading, refetch: fetchCart };
}
