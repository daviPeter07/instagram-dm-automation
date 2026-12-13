import Link from "next/link";

import { cn } from "@/lib/utils";

import { formatDay, postName } from "../format";
import type { Post } from "../types";
import { PostImage } from "./post-image";

/** Leva ao lugar certo: criar, editar a única automação ou escolher entre várias. */
export function postHref({ mediaId, automations }: Post) {
  const [first, ...others] = automations;
  if (!first) return `/automacoes/nova?post=${mediaId}`;
  return others.length === 0 ? `/automacoes/${first.id}` : `/automacoes?post=${mediaId}`;
}

export function PostTile({ post }: { post: Post }) {
  return (
    <>
      <Link
        href={postHref(post)}
        className="group block rounded-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
      >
        <span className="relative block">
          <PostImage post={post} className="aspect-[4/5] rounded-sm" />
          <KeywordBubble automations={post.automations} />
        </span>
        <span className="mt-2 line-clamp-2 text-sm leading-snug group-hover:underline">
          {postName(post)}
        </span>
      </Link>
      <div className="flex flex-wrap gap-x-3 text-xs text-muted-foreground">
        <time dateTime={post.publishedAt}>{formatDay(post.publishedAt)}</time>
        <a
          href={post.permalink}
          target="_blank"
          rel="noreferrer"
          className="underline underline-offset-2 hover:text-foreground"
        >
          Ver no Instagram
        </a>
      </div>
    </>
  );
}

/** A palavra aparece como o comentário que a pessoa vai deixar no post. */
function KeywordBubble({ automations }: Pick<Post, "automations">) {
  const active = automations.some((automation) => automation.active);
  const keywords = automations
    .filter((automation) => automation.active === active)
    .flatMap((automation) => automation.keywords);
  const [first, ...others] = keywords;

  return (
    <span
      className={cn(
        "absolute bottom-2 left-2 max-w-[calc(100%-1rem)] truncate rounded-2xl rounded-bl-sm px-3 py-1.5 text-sm",
        !first && "border border-input bg-card text-muted-foreground",
        first && active && "bg-primary font-semibold text-primary-foreground",
        first && !active && "bg-card font-medium text-muted-foreground",
      )}
    >
      {first ? first.toLocaleUpperCase("pt-BR") : "Definir palavra"}
      {others.length > 0 && ` +${others.length}`}
      {first && !active && " (pausada)"}
    </span>
  );
}
