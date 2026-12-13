import { fireEvent, screen } from "@testing-library/react";

import { renderScreen, stubApi } from "@/test/render";

import type { Post, PostsResponse } from "../types";
import { isSyncing } from "../hooks";
import { PostsScreen } from "./posts-screen";

const post = (mediaId: string, caption: string, automations: Post["automations"] = []): Post => ({
  mediaId,
  caption,
  mediaType: "IMAGE",
  permalink: `https://www.instagram.com/p/${mediaId}`,
  publishedAt: "2026-12-01T12:00:00Z",
  automations,
});
const automation = (id: string, active = true) => ({
  id,
  name: id,
  active,
  keywords: ["operis"],
});

function show(response: Partial<PostsResponse>) {
  stubApi({
    "GET /api/posts": {
      body: {
        account: {
          username: "syncforge.company",
          connected: true,
          lastSyncedAt: "2026-12-12T12:00:00Z",
        },
        posts: [],
        generalAutomations: [],
        ...response,
      },
    },
  });
  renderScreen(<PostsScreen />);
}

afterEach(() => vi.unstubAllGlobals());

describe("PostsScreen", () => {
  it("leva cada post para criar, editar ou escolher a automação", async () => {
    show({
      posts: [
        post("m1", "Sem palavra"),
        post("m2", "Com uma", [automation("a1")]),
        post("m3", "Com duas", [automation("a2"), automation("a3")]),
      ],
    });

    const href = async (name: RegExp) =>
      (await screen.findByRole("link", { name })).getAttribute("href");
    expect(await href(/Sem palavra/)).toBe("/automacoes/nova?post=m1");
    expect(await href(/Com uma/)).toBe("/automacoes/a1");
    expect(await href(/Com duas/)).toBe("/automacoes?post=m3");
  });

  it("filtra os posts que ainda não têm palavra", async () => {
    show({ posts: [post("m1", "Primeiro"), post("m2", "Segundo", [automation("a1", false)])] });

    expect(await screen.findByText(/OPERIS \(pausada\)/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Sem palavra (1)" }));

    expect(screen.getByText("Primeiro")).toBeInTheDocument();
    expect(screen.queryByText("Segundo")).not.toBeInTheDocument();
  });

  it("explica como conectar quando não há conta", async () => {
    show({ account: undefined });
    expect(await screen.findByText(/Nenhuma conta do Instagram conectada/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Conectar Instagram" })).toHaveAttribute(
      "href",
      "/conta/conectar",
    );
    expect(screen.queryByRole("button", { name: /Atualizar posts/ })).not.toBeInTheDocument();
  });

  it("para de consultar se a primeira busca não terminar em um minuto", () => {
    const data = {
      account: { username: "syncforge.company", connected: true },
      posts: [],
      generalAutomations: [],
    };
    const openedAt = 1_000_000;
    expect(isSyncing(data, { since: openedAt }, openedAt + 59_000)).toBe(true);
    expect(isSyncing(data, { since: openedAt }, openedAt + 61_000)).toBe(false);
  });

  it("avisa quando a conta caiu e mantém os posts na tela", async () => {
    show({
      account: {
        username: "syncforge.company",
        connected: false,
        lastError: "Token vencido",
        lastSyncedAt: "2026-12-12T12:00:00Z",
      },
      posts: [post("m1", "Primeiro")],
    });
    expect(await screen.findByRole("alert")).toHaveTextContent("Token vencido");
    expect(screen.getByText("Primeiro")).toBeInTheDocument();
  });

  it("mostra o erro da API com opção de tentar de novo", async () => {
    stubApi({ "GET /api/posts": { status: 502, body: { detail: "A API não respondeu." } } });
    renderScreen(<PostsScreen />);
    expect(await screen.findByRole("alert")).toHaveTextContent("A API não respondeu.");
    expect(screen.getByRole("button", { name: "Tentar de novo" })).toBeInTheDocument();
  });
});
