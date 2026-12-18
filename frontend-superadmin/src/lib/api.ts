import type { ErrorResponse } from "@/types";

const API_URL =
  process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:18080/api/v1";

export class ApiError extends Error {
  status: number;
  code: string;
  fieldErrors: ErrorResponse["fieldErrors"];
  details: unknown[];

  constructor(res: Response, body: ErrorResponse) {
    super(body.message || `Request failed ${res.status}`);
    this.status = res.status;
    this.code = body.code;
    this.fieldErrors = body.fieldErrors ?? [];
    this.details = body.details ?? [];
    this.name = "ApiError";
  }
}

async function request<T>(
  input: RequestInfo | URL,
  init?: RequestInit,
): Promise<T> {
  const token =
    typeof window !== "undefined"
      ? localStorage.getItem("shopcore.token")
      : null;

  const headers: Record<string, string> = {
    Accept: "application/json",
    ...(init?.headers as Record<string, string> | undefined),
  };
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(`${API_URL}${input}`, {
    ...init,
    headers,
    cache: init?.method === "GET" ? "no-store" : undefined,
  });

  let body: unknown;
  const contentType = res.headers.get("content-type") ?? "";
  if (contentType.includes("application/json")) {
    try {
      body = await res.json();
    } catch {
      body = null;
    }
  }

  if (res.status === 401 && token && !String(input).includes("/auth/login")) {
    localStorage.removeItem("shopcore.token");
    localStorage.removeItem("shopcore-auth");
    if (typeof window !== "undefined" && window.location.pathname !== "/auth/login") {
      window.location.href = "/auth/login";
    }
  }

  if (!res.ok) {
    const errBody =
      body && typeof body === "object" && "code" in body
        ? (body as ErrorResponse)
        : {
            timestamp: "",
            status: res.status,
            error: res.statusText,
            code: "INTERNAL_ERROR",
            message: res.statusText,
            path: String(input),
            fieldErrors: [],
            details: [],
          };
    throw new ApiError(res as Response, errBody);
  }

  return (body as T) ?? (undefined as unknown as T);
}

export const api = {
  get: <T>(path: string, init?: RequestInit) =>
    request<T>(path, { ...init, method: "GET" }),
  post: <T>(path: string, body?: unknown, init?: RequestInit) =>
    request<T>(path, {
      ...init,
      method: "POST",
      headers: { "Content-Type": "application/json", ...(init?.headers as Record<string, string> | undefined) },
      body: body ? JSON.stringify(body) : undefined,
    }),
  put: <T>(path: string, body?: unknown, init?: RequestInit) =>
    request<T>(path, {
      ...init,
      method: "PUT",
      headers: { "Content-Type": "application/json", ...(init?.headers as Record<string, string> | undefined) },
      body: body ? JSON.stringify(body) : undefined,
    }),
  patch: <T>(path: string, body?: unknown, init?: RequestInit) =>
    request<T>(path, {
      ...init,
      method: "PATCH",
      headers: { "Content-Type": "application/json", ...(init?.headers as Record<string, string> | undefined) },
      body: body ? JSON.stringify(body) : undefined,
    }),
  del: <T>(path: string, init?: RequestInit) =>
    request<T>(path, { ...init, method: "DELETE" }),
};
