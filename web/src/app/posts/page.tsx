import type { Metadata } from "next";
import { Suspense } from "react";

import { PostsScreen } from "@/features/posts/components/posts-screen";

export const metadata: Metadata = { title: "Posts" };

export default function PostsPage() {
  return (
    <Suspense>
      <PostsScreen />
    </Suspense>
  );
}
