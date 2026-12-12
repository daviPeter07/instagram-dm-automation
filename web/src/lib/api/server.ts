import "server-only";

import { serverEnv } from "@/lib/env";

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

/**
 * Chamada à API Java feita no servidor do Next (Server Components / Route Handlers).
 * O navegador nunca fala direto com a API.
 */
export async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(new URL(path, serverEnv.API_INTERNAL_URL), {
    ...init,
    headers: { Accept: "application/json", ...init?.headers },
    cache: "no-store",
  });

  if (!response.ok) {
    throw new ApiError(response.status, `API ${path} respondeu ${response.status}`);
  }

  return (await response.json()) as T;
}
