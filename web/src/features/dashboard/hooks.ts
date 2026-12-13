"use client";

import { useQuery } from "@tanstack/react-query";

import { api } from "@/lib/api/client";

import type { DashboardResponse, Period } from "./types";

/** Fuso do navegador, se for um nome de região (America/Manaus). Senão, a API usa o de Manaus. */
function browserZone() {
  const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
  return zone.includes("/") ? zone : undefined;
}

export function useDashboard(days: Period) {
  const zone = browserZone();
  const query = new URLSearchParams({ days: String(days), ...(zone ? { zone } : {}) });
  return useQuery({
    queryKey: ["dashboard", days, zone],
    queryFn: ({ signal }) => api<DashboardResponse>(`/dashboard?${query}`, { signal }),
    refetchInterval: 60_000,
  });
}
