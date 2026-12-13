"use client";

import { ImageOff, Play } from "lucide-react";
import { useState } from "react";

import { cn } from "@/lib/utils";

import type { Post } from "../types";

type PostImageProps = { post: Pick<Post, "imageUrl" | "mediaType">; className?: string };

/** Imagem do post. O link da Meta pode faltar ou vencer; nesses casos mostra um ícone. */
export function PostImage({ post, className }: PostImageProps) {
  const [brokenUrl, setBrokenUrl] = useState<string>();
  const visible = post.imageUrl && post.imageUrl !== brokenUrl;

  return (
    <span className={cn("relative block overflow-hidden bg-muted", className)}>
      {visible ? (
        // A imagem vem do servidor da Meta com link temporário; não passa pelo otimizador do Next.
        // eslint-disable-next-line @next/next/no-img-element
        <img
          src={post.imageUrl}
          alt=""
          loading="lazy"
          referrerPolicy="no-referrer"
          onError={() => setBrokenUrl(post.imageUrl)}
          className="size-full object-cover"
        />
      ) : (
        <span className="grid size-full place-items-center text-muted-foreground">
          <ImageOff className="size-6" aria-hidden />
        </span>
      )}
      {post.mediaType === "VIDEO" && (
        <span className="absolute top-2 right-2 rounded-full bg-[#00072d]/70 p-1.5 text-white">
          <Play className="size-3 fill-current" aria-hidden />
        </span>
      )}
    </span>
  );
}
