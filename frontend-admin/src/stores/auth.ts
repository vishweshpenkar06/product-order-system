import { create } from "zustand";
import { persist, createJSONStorage } from "zustand/middleware";
import { api } from "@/lib/api";
import type { AuthResponse, UserResponse, UserSummary } from "@/types";

interface AuthState {
  token: string | null;
  user: UserResponse | null;
  summary: UserSummary | null;
  expiresAt: number | null; // epoch ms
  isHydrated: boolean;

  setAuth: (res: AuthResponse) => void;
  login: (email: string, password: string) => Promise<void>;
  register: (
    data: {
      name: string;
      email: string;
      password: string;
      phone?: string;
    },
  ) => Promise<void>;
  me: () => Promise<void>;
  logout: () => void;
  clearAuth: () => void;

  isAuthenticated: () => boolean;
  hasRole: (role: "USER" | "ADMIN" | "SUPER_ADMIN") => boolean;
  canAccess: (path: string) => boolean;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      token: null,
      user: null,
      summary: null,
      expiresAt: null,
      isHydrated: false,

      setAuth: async (res) => {
        const expiresAt = Date.now() + res.expiresInSeconds * 1000;
        set({ token: res.accessToken, summary: res.user, expiresAt });
        localStorage.setItem("shopcore.token", res.accessToken);
        try {
          const full = await api.get<UserResponse>("/auth/me");
          set({ user: full });
        } catch {
          // non-fatal: summary already carries id/name/email/role
        }
      },

      login: async (email, password) => {
        const res = await api.post<AuthResponse>("/auth/login", {
          email,
          password,
        });
        await get().setAuth(res);
      },

      register: async (data) => {
        await api.post<UserResponse>("/auth/register", data);
        await get().login(data.email, data.password);
      },

      me: async () => {
        const res = await api.get<UserResponse>("/auth/me");
        set({ user: res });
      },

      logout: () => {
        set({ token: null, user: null, summary: null, expiresAt: null });
        localStorage.removeItem("shopcore.token");
      },

      clearAuth: () =>
        set({ token: null, user: null, summary: null, expiresAt: null }),

      isAuthenticated: () => {
        const { token, expiresAt } = get();
        return !!token && !!expiresAt && Date.now() < expiresAt;
      },

      hasRole: (role) => {
        const user = get().user ?? get().summary;
        const hierarchy: Record<string, number> = {
          USER: 0,
          ADMIN: 1,
          SUPER_ADMIN: 2,
        };
        return user ? hierarchy[user.role] >= hierarchy[role] : false;
      },

      canAccess: (path) => {
        if (path.startsWith("/super-admin"))
          return get().hasRole("SUPER_ADMIN");
        if (path.startsWith("/admin")) return get().hasRole("ADMIN");
        return get().isAuthenticated();
      },
    }),
    {
      name: "shopcore-auth",
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({
        token: state.token,
        summary: state.summary,
        expiresAt: state.expiresAt,
      }),
      onRehydrateStorage: () => (state) => {
        if (state) state.isHydrated = true;
      },
    }),
  );
