import { create } from "zustand";
import { api } from "@/lib/api";
import type { CartResponse } from "@/types";

interface CartState {
  cart: CartResponse | null;
  loading: boolean;
  fetchCart: () => Promise<void>;
  setCart: (c: CartResponse | null) => void;
  addItem: (productId: number, quantity: number) => Promise<void>;
  clear: () => void;
}

export const useCartStore = create<CartState>((set, get) => ({
  cart: null,
  loading: false,
  fetchCart: async () => {
    const token = typeof window !== "undefined" ? localStorage.getItem("shopcore.token") : null;
    if (!token) { set({ cart: null }); return; }
    set({ loading: true });
    try { set({ cart: await api.get<CartResponse>("/cart") }); }
    catch { set({ cart: null }); }
    finally { set({ loading: false }); }
  },
  setCart: (c) => set({ cart: c }),
  addItem: async (productId, quantity) => {
    const updated = await api.post<CartResponse>("/cart/items", { productId, quantity });
    set({ cart: updated });
  },
  clear: () => set({ cart: null }),
}));
