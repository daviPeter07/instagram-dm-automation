import type { Metadata } from "next";
import { DM_Sans } from "next/font/google";
import { cookies } from "next/headers";
import type { ReactNode } from "react";

import { AppSidebar } from "@/components/app-sidebar";
import { SidebarInset, SidebarProvider, SidebarTrigger } from "@/components/ui/sidebar";
import { TooltipProvider } from "@/components/ui/tooltip";

import { Providers } from "./providers";
import "./globals.css";

const dmSans = DM_Sans({ subsets: ["latin"], variable: "--font-dm-sans" });

export const metadata: Metadata = {
  title: { default: "Automação Instagram · SyncForge", template: "%s · SyncForge" },
  description: "Painel da automação de comentário para DM da SyncForge.",
  robots: { index: false, follow: false },
};

export default async function RootLayout({ children }: { children: ReactNode }) {
  // O menu lembra se estava aberto ou encolhido.
  const sidebarOpen = (await cookies()).get("sidebar_state")?.value !== "false";

  return (
    <html lang="pt-BR" className={dmSans.variable} suppressHydrationWarning>
      <body className="font-sans">
        <Providers>
          <TooltipProvider>
            <SidebarProvider defaultOpen={sidebarOpen}>
              <AppSidebar />
              <SidebarInset>
                <div className="flex h-12 items-center border-b px-3">
                  <SidebarTrigger aria-label="Abrir ou fechar o menu" />
                </div>
                <div className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6">{children}</div>
              </SidebarInset>
            </SidebarProvider>
          </TooltipProvider>
        </Providers>
      </body>
    </html>
  );
}
