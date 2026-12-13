import { fireEvent, screen, waitFor, within } from "@testing-library/react";

import { renderScreen, stubApi } from "@/test/render";

import type { DashboardResponse } from "../types";
import { DashboardScreen } from "./dashboard-screen";

const zone = encodeURIComponent(Intl.DateTimeFormat().resolvedOptions().timeZone);
const url = (days: number) =>
  zone.includes("%2F")
    ? `GET /api/dashboard?days=${days}&zone=${zone}`
    : `GET /api/dashboard?days=${days}`;

const totals = (
  dmsSent: number,
  peopleReached: number,
  failures: number,
  matchedComments: number,
) => ({
  dmsSent,
  peopleReached,
  failures,
  matchedComments,
});

function dashboard(changes: Partial<DashboardResponse> = {}): DashboardResponse {
  return {
    from: "2026-11-14",
    to: "2026-12-13",
    totals: totals(12, 10, 1, 20),
    previous: totals(9, 10, 0, 15),
    daily: [{ date: "2026-12-13", dmsSent: 12, failures: 1 }],
    byAutomation: [{ automationId: "a1", matchedComments: 20, dmsSent: 12, failures: 1 }],
    ...changes,
  };
}

const automations = [
  { id: "a1", name: "Operis", active: true },
  { id: "a2", name: "SIGEM", active: true },
  { id: "a3", name: "Antiga", active: false },
];

function show(body: DashboardResponse, searchParams = "", days = 30) {
  const sent = stubApi({
    [url(days)]: { body },
    [url(7)]: { body },
    "GET /api/automations": { body: automations },
  });
  renderScreen(<DashboardScreen />, searchParams);
  return sent;
}

const card = (name: string) => screen.findByRole("group", { name });

afterEach(() => vi.unstubAllGlobals());

describe("DashboardScreen", () => {
  it("mostra os quatro números com a comparação", async () => {
    show(dashboard());

    const dms = within(await card("DMs enviadas"));
    expect(dms.getByText("12")).toBeInTheDocument();
    expect(dms.getByText("+3 em relação ao período anterior")).toBeInTheDocument();
    const people = within(await card("Pessoas alcançadas"));
    expect(people.getByText("10")).toBeInTheDocument();
    expect(people.getByText("igual ao período anterior")).toBeInTheDocument();
    expect(within(await card("Falhas")).getByText("1")).toBeInTheDocument();
    expect(await within(await card("Automações ativas")).findByText("2")).toBeInTheDocument();
    expect(screen.queryByText(/Os números aparecem quando/)).not.toBeInTheDocument();
  });

  it("explica por que está tudo zerado", async () => {
    show(dashboard({ totals: totals(0, 0, 0, 0), previous: totals(0, 0, 0, 0), byAutomation: [] }));

    expect(
      await screen.findByText("Os números aparecem quando alguém comentar a palavra num post."),
    ).toBeInTheDocument();
    expect(within(await card("DMs enviadas")).getByText("0")).toBeInTheDocument();
  });

  it("troca o período", async () => {
    const sent = show(dashboard());
    await within(await card("DMs enviadas")).findByText("12");

    fireEvent.click(screen.getByRole("button", { name: "7 dias" }));

    await waitFor(() => expect(sent.map((call) => call.call)).toContain(url(7)));
    expect(screen.getByRole("button", { name: "7 dias" })).toHaveAttribute("aria-pressed", "true");
  });

  it("lê o período do endereço", async () => {
    const sent = show(dashboard(), "?periodo=7", 7);

    await waitFor(() => expect(sent.map((call) => call.call)).toContain(url(7)));
  });

  it("mostra o erro da API com opção de tentar de novo", async () => {
    stubApi({
      [url(30)]: { status: 500, body: { status: 500, detail: "Erro inesperado no servidor." } },
      "GET /api/automations": { body: automations },
    });
    renderScreen(<DashboardScreen />);

    const alert = await screen.findByRole("alert");
    expect(within(alert).getByText("Não foi possível carregar a Visão geral")).toBeInTheDocument();
    expect(within(alert).getByRole("button", { name: "Tentar de novo" })).toBeInTheDocument();
  });
});
