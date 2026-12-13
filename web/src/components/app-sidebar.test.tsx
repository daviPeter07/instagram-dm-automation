import { fireEvent, screen, waitFor } from "@testing-library/react";

import { SidebarProvider, SidebarTrigger } from "@/components/ui/sidebar";
import type { Account } from "@/features/posts/types";
import { renderScreen, stubApi } from "@/test/render";

import { AppSidebar } from "./app-sidebar";

let pathname = "/";
vi.mock("next/navigation", () => ({ usePathname: () => pathname }));

function show(path: string, account?: Account, phone = false) {
  pathname = path;
  vi.stubGlobal(
    "matchMedia",
    vi.fn(() => ({ matches: phone, addEventListener: vi.fn(), removeEventListener: vi.fn() })),
  );
  stubApi({ "GET /api/posts": { body: { account, posts: [], generalAutomations: [] } } });
  renderScreen(
    <SidebarProvider>
      <SidebarTrigger aria-label="Abrir ou fechar o menu" />
      <AppSidebar />
    </SidebarProvider>,
  );
}

const connected: Account = { username: "syncforge.company", connected: true };

afterEach(() => vi.unstubAllGlobals());

describe("AppSidebar", () => {
  it("marca a página atual", () => {
    show("/automacoes/nova", connected);

    expect(screen.getByRole("link", { name: "Automações" })).toHaveAttribute(
      "aria-current",
      "page",
    );
    expect(screen.getByRole("link", { name: "Visão geral" })).not.toHaveAttribute("aria-current");
    expect(screen.getByRole("link", { name: "Posts" })).toHaveAttribute("href", "/posts");
  });

  it("mostra a conta conectada", async () => {
    show("/", connected);

    expect(await screen.findByText("@syncforge.company")).toBeInTheDocument();
    expect(screen.getByText("Conectada")).toBeInTheDocument();
  });

  it("leva da conta no rodapé para a tela Conta", async () => {
    show("/", connected);

    expect(await screen.findByText("@syncforge.company")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /@syncforge.company/ })).toHaveAttribute(
      "href",
      "/conta",
    );
  });

  it("mostra quando a conta caiu", async () => {
    show("/", { ...connected, connected: false });

    expect(await screen.findByText("Desconectada")).toBeInTheDocument();
  });

  it("no celular, fecha a gaveta ao escolher uma página", async () => {
    show("/", connected, true);
    fireEvent.click(screen.getByRole("button", { name: "Abrir ou fechar o menu" }));
    fireEvent.click(await screen.findByRole("link", { name: "Posts" }));

    await waitFor(() =>
      expect(screen.queryByRole("link", { name: "Posts" })).not.toBeInTheDocument(),
    );
  });

  it("fala português nos controles do menu", () => {
    show("/", connected);

    expect(screen.queryByText(/Toggle Sidebar/)).not.toBeInTheDocument();
    expect(screen.queryByTitle("Toggle Sidebar")).not.toBeInTheDocument();
    expect(
      screen.getAllByRole("button", { name: "Abrir ou fechar o menu" }).length,
    ).toBeGreaterThan(1);
  });

  it("mostra quando não há conta", async () => {
    show("/");

    expect(await screen.findByText("Conta não conectada")).toBeInTheDocument();
  });
});
