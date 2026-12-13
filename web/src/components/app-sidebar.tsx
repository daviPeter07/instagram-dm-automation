"use client";

import { Images, LayoutDashboard, Zap } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";

import { AccountStatus } from "@/components/account-status";
import { SyncForgeMark } from "@/components/syncforge-mark";
import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarGroup,
  SidebarGroupContent,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarRail,
  useSidebar,
} from "@/components/ui/sidebar";

const pages = [
  { href: "/", label: "Visão geral", icon: LayoutDashboard },
  { href: "/posts", label: "Posts", icon: Images },
  { href: "/automacoes", label: "Automações", icon: Zap },
];

function isCurrent(href: string, pathname: string) {
  return href === "/" ? pathname === "/" : pathname === href || pathname.startsWith(`${href}/`);
}

export function AppSidebar() {
  const pathname = usePathname();
  // No celular o menu é uma gaveta: escolher uma página fecha a gaveta.
  const { setOpenMobile } = useSidebar();
  const close = () => setOpenMobile(false);

  return (
    <Sidebar collapsible="icon">
      <SidebarHeader>
        <SidebarMenu>
          <SidebarMenuItem>
            <SidebarMenuButton size="lg" render={<Link href="/" onClick={close} />}>
              <span className="flex size-8 shrink-0 items-center justify-center rounded-md bg-sidebar-primary text-sidebar-primary-foreground">
                <SyncForgeMark className="size-5" />
              </span>
              <span className="grid leading-tight">
                <span className="font-bold tracking-tight text-sidebar-accent-foreground">
                  SyncForge
                </span>
                <span className="text-xs">Automação Instagram</span>
              </span>
            </SidebarMenuButton>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarHeader>

      <SidebarContent>
        <SidebarGroup>
          <SidebarGroupContent>
            <nav aria-label="Principal">
              <SidebarMenu>
                {pages.map(({ href, label, icon: Icon }) => {
                  const current = isCurrent(href, pathname);
                  return (
                    <SidebarMenuItem key={href}>
                      <SidebarMenuButton
                        isActive={current}
                        tooltip={label}
                        render={
                          <Link
                            href={href}
                            aria-current={current ? "page" : undefined}
                            onClick={close}
                          />
                        }
                      >
                        <Icon aria-hidden />
                        <span>{label}</span>
                      </SidebarMenuButton>
                    </SidebarMenuItem>
                  );
                })}
              </SidebarMenu>
            </nav>
          </SidebarGroupContent>
        </SidebarGroup>
      </SidebarContent>

      <SidebarFooter>
        <AccountStatus />
      </SidebarFooter>
      <SidebarRail />
    </Sidebar>
  );
}
