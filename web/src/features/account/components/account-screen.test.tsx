import { screen } from "@testing-library/react";

import type { Account } from "@/features/posts/types";
import { renderScreen, stubApi } from "@/test/render";

import { AccountScreen } from "./account-screen";

function show(account?: Account, searchParams = "") {
  stubApi({ "GET /api/posts": { body: { account, posts: [], generalAutomations: [] } } });
  renderScreen(<AccountScreen />, searchParams);
}

const connected: Account = { username: "syncforge.company", connected: true };

describe("AccountScreen", () => {
  it("sem conta, oferece conectar o Instagram", async () => {
    show(undefined);

    expect(await screen.findByText("Nenhuma conta conectada")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Conectar Instagram" })).toHaveAttribute(
      "href",
      "/conta/conectar",
    );
  });

  it("mostra a conta conectada", async () => {
    show(connected);

    expect(await screen.findByText("@syncforge.company")).toBeInTheDocument();
    expect(screen.getByText("Conectada e recebendo comentários")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Conectar de novo" })).toHaveAttribute(
      "href",
      "/conta/conectar",
    );
  });

  it("explica por que a conta caiu e como voltar", async () => {
    show({ ...connected, connected: false, lastError: "A Meta recusou o token" });

    expect(await screen.findByText("A conta do Instagram foi desconectada")).toBeInTheDocument();
    expect(screen.getByText("A Meta recusou o token")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Conectar de novo" })).toBeInTheDocument();
  });

  it("confirma quando o login deu certo", async () => {
    show(connected, "?instagram=conectado");

    expect(await screen.findByText("Instagram conectado")).toBeInTheDocument();
  });

  it("avisa quando o login foi cancelado", async () => {
    show(undefined, "?instagram=cancelado");

    expect(await screen.findByText("Login cancelado")).toBeInTheDocument();
  });

  it("explica cada erro de login", async () => {
    show(undefined, "?instagram=erro&motivo=sem-conta");

    expect(await screen.findByText("Não foi possível conectar")).toBeInTheDocument();
    expect(screen.getByText(/nenhuma conta profissional/)).toBeInTheDocument();
  });

  it("diz quais variáveis faltam quando o login não está configurado", async () => {
    show(undefined, "?instagram=erro&motivo=nao-configurado");

    expect(await screen.findByText(/META_APP_SECRET/)).toBeInTheDocument();
  });

  it("tem uma explicação geral para erros desconhecidos", async () => {
    show(undefined, "?instagram=erro&motivo=qualquer-coisa");

    expect(await screen.findByText("Não foi possível conectar")).toBeInTheDocument();
    expect(screen.getByText(/Tente de novo/)).toBeInTheDocument();
  });
});
