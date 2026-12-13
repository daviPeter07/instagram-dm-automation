"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";

import { api } from "@/lib/api/client";

import type { PostsResponse } from "./types";

export const postsKey = ["posts"] as const;

const POLL_EVERY = 2_000;
const GIVE_UP_AFTER = 60_000;

type Waiting = { since: number; previousSync?: string };
type Snapshot = { data?: PostsResponse; dataUpdatedAt: number; errorUpdatedAt: number };

/** Posts da conta. Enquanto uma busca está em andamento, consulta de novo até ela terminar. */
export function usePosts() {
  const client = useQueryClient();
  // Conta recém-conectada: a primeira busca já está a caminho quando a tela abre.
  const [waiting, setWaiting] = useState<Waiting>(() => ({ since: Date.now() }));
  const stillSyncing = ({ data, dataUpdatedAt, errorUpdatedAt }: Snapshot) =>
    isSyncing(data, waiting, Math.max(dataUpdatedAt, errorUpdatedAt));

  const query = useQuery({
    queryKey: postsKey,
    queryFn: ({ signal }) => api<PostsResponse>("/posts", { signal }),
    refetchInterval: ({ state }) => (stillSyncing(state) ? POLL_EVERY : false),
  });

  const sync = useMutation({
    mutationFn: () => api<void>("/posts/sync", { method: "POST" }),
    onSuccess: () => {
      const previousSync = client.getQueryData<PostsResponse>(postsKey)?.account?.lastSyncedAt;
      setWaiting({ since: Date.now(), previousSync });
      return client.invalidateQueries({ queryKey: postsKey });
    },
  });

  return { ...query, sync, syncing: sync.isPending || stillSyncing(query) };
}

/** Só a conta, para o menu e a tela Conta. Usa o mesmo cache dos posts e não fica consultando de novo. */
export function useAccount() {
  return useQuery({
    queryKey: postsKey,
    queryFn: ({ signal }) => api<PostsResponse>("/posts", { signal }),
    select: (data) => data.account,
  });
}

/** Terminou quando a data da última busca muda; depois de um minuto, desiste de esperar. */
export function isSyncing(data: PostsResponse | undefined, waiting: Waiting, now: number) {
  return (
    data?.account?.connected === true &&
    data.account.lastSyncedAt === waiting.previousSync &&
    now - waiting.since < GIVE_UP_AFTER
  );
}
