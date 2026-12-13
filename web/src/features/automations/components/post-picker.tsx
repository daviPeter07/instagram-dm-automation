"use client";

import { Check } from "lucide-react";

import { Button } from "@/components/ui/button";
import { PostImage } from "@/features/posts/components/post-image";
import { postName } from "@/features/posts/format";
import type { Post } from "@/features/posts/types";
import { cn } from "@/lib/utils";

type PostPickerProps = {
  posts: Post[];
  value: string[];
  onChange: (mediaIds: string[]) => void;
};

export function PostPicker({ posts, value, onChange }: PostPickerProps) {
  const known = new Set(posts.map((post) => post.mediaId));
  const deleted = value.filter((mediaId) => !known.has(mediaId));

  const toggle = (mediaId: string) =>
    onChange(value.includes(mediaId) ? value.filter((id) => id !== mediaId) : [...value, mediaId]);

  return (
    <div className="space-y-2">
      <ul className="grid max-h-72 grid-cols-4 gap-1.5 overflow-y-auto p-1 sm:grid-cols-6">
        {posts.map((post) => {
          const selected = value.includes(post.mediaId);
          return (
            <li key={post.mediaId}>
              <button
                type="button"
                aria-pressed={selected}
                aria-label={postName(post)}
                title={postName(post)}
                onClick={() => toggle(post.mediaId)}
                className={cn(
                  "relative block w-full rounded-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
                  selected && "ring-3 ring-primary",
                )}
              >
                <PostImage post={post} className="aspect-square rounded-sm" />
                {selected && (
                  <span className="absolute bottom-1 left-1 grid size-5 place-items-center rounded-full bg-primary text-primary-foreground">
                    <Check className="size-3.5" aria-hidden />
                  </span>
                )}
              </button>
            </li>
          );
        })}
      </ul>
      {deleted.length > 0 && (
        <div className="flex flex-wrap items-center gap-3 text-sm text-muted-foreground">
          <p>
            {deleted.length === 1
              ? "1 post desta automação foi apagado do Instagram."
              : `${deleted.length} posts desta automação foram apagados do Instagram.`}
          </p>
          <Button
            variant="outline"
            size="sm"
            onClick={() => onChange(value.filter((mediaId) => known.has(mediaId)))}
          >
            Tirar da automação
          </Button>
        </div>
      )}
    </div>
  );
}
