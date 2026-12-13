"use client";

import Link from "next/link";

import {
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  useSidebar,
} from "@/components/ui/sidebar";
import { useAccount } from "@/features/posts/hooks";
import { cn } from "@/lib/utils";

/** Rodapé do menu: a conta do Instagram e se ela está respondendo. O aviso completo fica em Posts. */
export function AccountStatus() {
  const { data: account, isPending } = useAccount();
  const { setOpenMobile } = useSidebar();

  const state = isPending
    ? { label: "Verificando a conta", tone: "bg-sidebar-foreground/40" }
    : !account
      ? { label: "Conta não conectada", tone: "bg-sidebar-foreground/40" }
      : account.connected
        ? { label: "Conectada", tone: "bg-emerald-400" }
        : { label: "Desconectada", tone: "bg-red-400" };

  return (
    <SidebarMenu>
      <SidebarMenuItem>
        <SidebarMenuButton
          size="lg"
          tooltip={account ? `@${account.username}: ${state.label}` : state.label}
          render={<Link href="/posts" onClick={() => setOpenMobile(false)} />}
        >
          <span className="relative flex size-8 shrink-0 items-center justify-center rounded-md bg-sidebar-accent text-xs font-bold text-sidebar-accent-foreground uppercase">
            {account?.username.slice(0, 2) ?? "ig"}
            <span
              aria-hidden
              className={cn(
                "absolute -right-0.5 -bottom-0.5 size-2.5 rounded-full ring-2 ring-sidebar",
                state.tone,
              )}
            />
          </span>
          <span className="grid min-w-0 leading-tight">
            {account && <span className="truncate font-semibold">@{account.username}</span>}
            <span className="truncate text-xs text-sidebar-foreground/80">{state.label}</span>
          </span>
        </SidebarMenuButton>
      </SidebarMenuItem>
    </SidebarMenu>
  );
}
