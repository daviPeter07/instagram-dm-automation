"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";

import { SyncForgeMark } from "@/components/syncforge-mark";
import { cn } from "@/lib/utils";

const links = [
  { href: "/", label: "Posts" },
  { href: "/automacoes", label: "Automações" },
];

export function SiteHeader() {
  const pathname = usePathname();

  return (
    <header className="border-b bg-card">
      <div className="mx-auto flex h-14 max-w-6xl items-center gap-6 px-4 sm:gap-10 sm:px-6">
        <Link href="/" className="flex items-center gap-2 font-bold tracking-tight">
          <SyncForgeMark className="size-5" />
          SyncForge
        </Link>
        <nav aria-label="Principal" className="flex h-full gap-1">
          {links.map(({ href, label }) => {
            const current = href === "/" ? pathname === "/" : pathname.startsWith(href);
            return (
              <Link
                key={href}
                href={href}
                aria-current={current ? "page" : undefined}
                className={cn(
                  "flex items-center border-b-2 border-transparent px-3 text-sm text-muted-foreground hover:text-foreground",
                  current && "border-primary font-semibold text-foreground",
                )}
              >
                {label}
              </Link>
            );
          })}
        </nav>
      </div>
    </header>
  );
}
