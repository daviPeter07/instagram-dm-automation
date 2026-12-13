import { screen } from "@testing-library/react";

import { SidebarProvider } from "@/components/ui/sidebar";
import type { Account } from "@/features/posts/types";
import { renderScreen, stubApi } from "@/test/render";

import { AppSidebar } from "./app-sidebar";

let pathname = "/";
vi.mock("next/navigation", () => ({ usePathname: () => pathname }));

function show(path: string, account?: Account) {
  pathname = path;
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: false, addEventListener: vi.fn(), removeEventListener: vi.fn() })),
  );
  stubApi({ "GET /api/posts": { body: { account, posts: [], generalAutomations: [] } } });
  renderScreen(
    <SidebarProvider>
      <AppSidebar />
    </SidebarProvider>,
  );
}

const connected: Account = { username: "syncforge.company", connected: true };

afterEach(() => vi.unstubAllGlobals());

describe("AppSidebar", () => {
  it("marca a página atual", () => {
    show("/automacoes/nova", connected);

    expect(screen.getByRole("link", { name: "Automações" })).toHaveAttribute("aria-current", "page");
    expect(screen.getByRole("link", { name: "Visão geral" })).not.toHaveAttribute("aria-current");
    expect(screen.getByRole("link", { name: "Posts" })).toHaveAttribute("href", "/posts");
  });

  it("mostra a conta conectada", async () => {
    show("/", connected);

    expect(await screen.findByText("@syncforge.company")).toBeInTheDocument();
    expect(screen.getByText("Conectada")).toBeInTheDocument();
  });

  it("mostra quando a conta caiu", async () => {
    show("/", { ...connected, connected: false });

    expect(await screen.findByText("Desconectada")).toBeInTheDocument();
  });

  it("mostra quando não há conta", async () => {
    show("/");

    expect(await screen.findByText("Conta não conectada")).toBeInTheDocument();
  });
});
