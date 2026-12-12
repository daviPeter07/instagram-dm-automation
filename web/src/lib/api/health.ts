import "server-only";

import { apiFetch } from "@/lib/api/server";

export type ApiHealth = { status: "UP" | "DOWN" | "OUT_OF_SERVICE" | "UNKNOWN" };

export async function getApiHealth(): Promise<ApiHealth> {
  try {
    return await apiFetch<ApiHealth>("/actuator/health");
  } catch {
    return { status: "DOWN" };
  }
}
