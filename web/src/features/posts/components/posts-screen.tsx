"use client";

import { RefreshCw } from "lucide-react";
import { parseAsStringLiteral, useQueryState } from "nuqs";
import { toast } from "sonner";

import { LinkButton } from "@/components/link-button";
import { Notice } from "@/components/notice";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { cn } from "@/lib/utils";

import { formatMoment } from "../format";
import { usePosts } from "../hooks";
import type { Post, PostsResponse } from "../types";
import { PostTile } from "./post-tile";

const filters = {
  todos: { label: "Todos", matches: () => true },
  configurados: {
    label: "Com palavra",
    matches: (post: Post) => post.automations.length > 0,
  },
  pendentes: { label: "Sem palavra", matches: (post: Post) => post.automations.length === 0 },
};
type Filter = keyof typeof filters;
const filterNames = Object.keys(filters) as Filter[];

const grid = "grid grid-cols-2 gap-x-2 gap-y-6 sm:grid-cols-3 lg:grid-cols-5";

export function PostsScreen() {
  const { data, error, refetch, sync, syncing } = usePosts();

  const requestSync = () =>
    sync.mutate(undefined, { onError: (problem) => toast.error(errorMessage(problem)) });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Posts</h1>
          <p className="text-sm text-muted-foreground">
            {data?.account
              ? `@${data.account.username}${
                  data.account.lastSyncedAt
                    ? `, atualizado em ${formatMoment(data.account.lastSyncedAt)}`
                    : ""
                }`
              : "Escolha um post para definir a palavra e a mensagem dele."}
          </p>
        </div>
        {data?.account?.connected && (
          <Button variant="outline" size="lg" onClick={requestSync} disabled={syncing}>
            <RefreshCw className={cn(syncing && "motion-safe:animate-spin")} aria-hidden />
            {syncing ? "Atualizando posts" : "Atualizar posts"}
          </Button>
        )}
      </div>

      {error && !data ? (
        <Notice
          tone="error"
          title="Não foi possível carregar os posts"
          action={
            <Button variant="outline" size="lg" onClick={() => refetch()}>
              Tentar de novo
            </Button>
          }
        >
          {errorMessage(error)}
        </Notice>
      ) : data ? (
        <Posts data={data} syncing={syncing} />
      ) : (
        <div className={grid} aria-label="Carregando posts" role="status">
          {Array.from({ length: 10 }, (_, index) => (
            <Skeleton key={index} className="aspect-[4/5] rounded-sm" />
          ))}
        </div>
      )}
    </div>
  );
}

function Posts({ data, syncing }: { data: PostsResponse; syncing: boolean }) {
  const [filter, setFilter] = useQueryState(
    "mostrar",
    parseAsStringLiteral(filterNames).withDefault("todos"),
  );
  const { account, posts, generalAutomations } = data;

  if (!account) {
    return (
      <Notice title="Nenhuma conta do Instagram conectada">
        Preencha as variáveis <code>META_*</code> no servidor e suba a API de novo. Os posts
        aparecem aqui em seguida.
      </Notice>
    );
  }

  const visible = posts.filter(filters[filter].matches);

  return (
    <>
      {!account.connected && (
        <Notice tone="error" title="A conta do Instagram foi desconectada">
          <p>{account.lastError}</p>
          <p>
            Gere um token novo no painel da Meta e atualize <code>META_ACCESS_TOKEN</code> e{" "}
            <code>META_TOKEN_ISSUED_AT</code> no servidor.
          </p>
        </Notice>
      )}

      {generalAutomations.length > 0 && (
        <Notice
          title="Há automações que valem para todos os posts"
          action={
            <LinkButton href="/automacoes" variant="outline">
              Ver automações
            </LinkButton>
          }
        >
          {generalAutomations.map((automation) => automation.name).join(", ")}. A palavra definida
          em um post tem prioridade sobre elas.
        </Notice>
      )}

      {posts.length === 0 ? (
        account.lastSyncedAt ? (
          <Notice title="Esta conta ainda não tem posts">
            Publique no Instagram e clique em “Atualizar posts”.
          </Notice>
        ) : (
          account.connected && (
            <Notice
              tone={syncing ? "info" : "error"}
              title={syncing ? "Buscando os posts no Instagram" : "Os posts ainda não chegaram"}
            >
              {syncing
                ? "Costuma levar alguns segundos."
                : "Confira se o worker está no ar e clique em “Atualizar posts”."}
            </Notice>
          )
        )
      ) : (
        <>
          <div role="group" aria-label="Mostrar" className="flex flex-wrap gap-1">
            {filterNames.map((name) => (
              <Button
                key={name}
                variant={filter === name ? "secondary" : "ghost"}
                aria-pressed={filter === name}
                onClick={() => setFilter(name)}
              >
                {filters[name].label} ({posts.filter(filters[name].matches).length})
              </Button>
            ))}
          </div>
          {visible.length > 0 ? (
            <ul className={grid}>
              {visible.map((post) => (
                <li key={post.mediaId}>
                  <PostTile post={post} />
                </li>
              ))}
            </ul>
          ) : (
            <p className="py-10 text-muted-foreground">
              {filter === "pendentes"
                ? "Todos os posts já têm uma palavra."
                : "Nenhum post tem palavra ainda. Escolha um em “Todos”."}
            </p>
          )}
        </>
      )}
    </>
  );
}
