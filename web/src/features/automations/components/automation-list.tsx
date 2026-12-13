"use client";

import Link from "next/link";
import { parseAsString, useQueryState } from "nuqs";
import { toast } from "sonner";

import { LinkButton } from "@/components/link-button";
import { Notice } from "@/components/notice";
import { PageHeader } from "@/components/page-header";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Switch } from "@/components/ui/switch";
import { PostImage } from "@/features/posts/components/post-image";
import { usePosts } from "@/features/posts/hooks";
import type { Post } from "@/features/posts/types";
import { ApiProblem, errorMessage } from "@/lib/api/problem";

import { useAutomations, useChangeStatus } from "../hooks";
import type { Automation } from "../types";

export function AutomationList() {
  const [mediaId, setMediaId] = useQueryState("post", parseAsString);
  const { data, error, refetch } = useAutomations();
  const { data: posts } = usePosts();

  const visible = mediaId
    ? data?.filter((automation) => automation.mediaIds.includes(mediaId))
    : data;

  return (
    <div className="space-y-6">
      <PageHeader
        title={mediaId ? "Automações deste post" : "Automações"}
        description="Cada automação responde a uma palavra com uma DM."
        actions={
          <>
            {mediaId && (
              <Button variant="outline" size="lg" onClick={() => setMediaId(null)}>
                Ver todas
              </Button>
            )}
            <LinkButton href={`/automacoes/nova${mediaId ? `?post=${mediaId}` : ""}`}>
              Nova automação
            </LinkButton>
          </>
        }
      />

      {error && !data ? (
        <Notice
          tone="error"
          title="Não foi possível carregar as automações"
          action={
            <Button variant="outline" size="lg" onClick={() => refetch()}>
              Tentar de novo
            </Button>
          }
        >
          {errorMessage(error)}
        </Notice>
      ) : !visible ? (
        <Skeleton className="h-64" role="status" aria-label="Carregando automações" />
      ) : visible.length === 0 ? (
        <Notice
          title="Nenhuma automação ainda"
          action={
            <LinkButton href="/posts" variant="outline">
              Escolher um post
            </LinkButton>
          }
        >
          Escolha um post e defina a palavra que as pessoas vão comentar.
        </Notice>
      ) : (
        <ul className="divide-y rounded-lg border bg-card">
          {visible.map((automation) => (
            <AutomationRow key={automation.id} automation={automation} posts={posts?.posts ?? []} />
          ))}
        </ul>
      )}
    </div>
  );
}

function AutomationRow({ automation, posts }: { automation: Automation; posts: Post[] }) {
  const changeStatus = useChangeStatus();
  const firstPost = posts.find((post) => automation.mediaIds.includes(post.mediaId));

  const toggle = (active: boolean) =>
    changeStatus.mutate(
      { id: automation.id, active },
      {
        onSuccess: () => toast.success(active ? "Automação ativada" : "Automação pausada"),
        onError: (problem) =>
          toast.error(
            (problem instanceof ApiProblem && problem.errors[0]?.message) || errorMessage(problem),
          ),
      },
    );

  return (
    <li className="flex items-center gap-4 px-4 py-3">
      {firstPost && <PostImage post={firstPost} className="size-12 shrink-0 rounded-sm" />}
      <div className="min-w-0 flex-1">
        <Link href={`/automacoes/${automation.id}`} className="font-semibold hover:underline">
          {automation.name}
        </Link>
        <p className="truncate text-sm text-muted-foreground">
          {automation.keywords.map((word) => word.toLocaleUpperCase("pt-BR")).join(", ")} em{" "}
          {describeTarget(automation)}
        </p>
      </div>
      <Switch
        checked={automation.active}
        disabled={changeStatus.isPending}
        onCheckedChange={toggle}
        aria-label={`${automation.name}: ${automation.active ? "ativa" : "pausada"}`}
      />
    </li>
  );
}

function describeTarget({ target, mediaIds }: Automation) {
  if (target === "ALL_MEDIA") return "todos os posts";
  return mediaIds.length === 1 ? "1 post" : `${mediaIds.length} posts`;
}
