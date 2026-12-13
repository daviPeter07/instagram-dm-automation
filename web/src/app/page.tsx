import { Suspense } from "react";

import { PostsScreen } from "@/features/posts/components/posts-screen";

export default function HomePage() {
  return (
    <Suspense>
      <PostsScreen />
    </Suspense>
  );
}
