"use client";

import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import { postsKey } from "@/features/posts/hooks";
import { api } from "@/lib/api/client";

import type { Automation, AutomationInput, DmPreview } from "./types";

const automationsKey = ["automations"] as const;

export function useAutomations() {
  return useQuery({
    queryKey: automationsKey,
    queryFn: ({ signal }) => api<Automation[]>("/automations", { signal }),
  });
}

export function useAutomation(id: string) {
  return useQuery({
    queryKey: [...automationsKey, id],
    queryFn: ({ signal }) => api<Automation>(`/automations/${id}`, { signal }),
    // O formulário é preenchido uma vez; dados velhos não podem entrar nele.
    staleTime: 0,
    gcTime: 0,
    retry: false,
  });
}

function useRefresh() {
  const client = useQueryClient();
  return () =>
    Promise.all([
      client.invalidateQueries({ queryKey: automationsKey, exact: true }),
      client.invalidateQueries({ queryKey: postsKey }),
    ]);
}

export function useSaveAutomation(id?: string) {
  const refresh = useRefresh();
  return useMutation({
    mutationFn: (input: AutomationInput) =>
      id
        ? api<Automation>(`/automations/${id}`, { method: "PUT", body: input })
        : api<Automation>("/automations", { method: "POST", body: input }),
    onSuccess: refresh,
  });
}

export function useChangeStatus() {
  const refresh = useRefresh();
  return useMutation({
    mutationFn: ({ id, active }: { id: string; active: boolean }) =>
      api<Automation>(`/automations/${id}/status`, { method: "PATCH", body: { active } }),
    onSuccess: refresh,
  });
}

export type DmPreviewInput = Pick<
  AutomationInput,
  | "dmText"
  | "productUrl"
  | "utmSource"
  | "utmMedium"
  | "utmCampaign"
  | "whatsappNumber"
  | "whatsappMessage"
>;

export function useDmPreview(input: DmPreviewInput) {
  return useQuery({
    queryKey: ["dm-preview", input],
    queryFn: ({ signal }) =>
      api<DmPreview>("/automations/dm-preview", { method: "POST", body: input, signal }),
    placeholderData: keepPreviousData,
    staleTime: Infinity,
    gcTime: 0,
  });
}
