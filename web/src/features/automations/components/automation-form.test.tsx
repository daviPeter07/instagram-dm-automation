import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";

import { renderScreen, stubApi } from "@/test/render";

import { emptyForm, toForm } from "../schema";
import type { Automation } from "../types";
import { AutomationForm } from "./automation-form";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));

const base = {
  "GET /api/posts": { body: { posts: [], generalAutomations: [] } },
  "POST /api/automations/dm-preview": {
    body: { text: "Oi, maria! https://syncforge.com.br", bytes: 1010, maxBytes: 1000 },
  },
};

const saved: Automation = {
  id: "a1",
  name: "Operis",
  active: true,
  matchType: "CONTAINS",
  target: "SPECIFIC_MEDIA",
  mediaIds: ["m1"],
  keywords: ["operis"],
  publicReplies: [],
  dmText: "Oi!",
};

const next = () => fireEvent.click(screen.getByRole("button", { name: "Continuar" }));
const back = () => fireEvent.click(screen.getByRole("button", { name: "Voltar" }));
const save = () => fireEvent.click(screen.getByRole("button", { name: "Salvar automação" }));
const keywordField = () => screen.getByLabelText("Palavras que disparam a resposta");

/** Título da etapa marcada na barra de etapas. */
function currentStep() {
  const steps = within(screen.getByRole("list", { name: "Etapas" }));
  return steps.getAllByRole("listitem").find((item) => item.getAttribute("aria-current") === "step")
    ?.textContent;
}

async function addKeyword(word: string) {
  await waitFor(() => expect(currentStep()).toContain("Palavra"));
  fireEvent.change(keywordField(), { target: { value: word } });
  fireEvent.keyDown(keywordField(), { key: "Enter" });
}

/** Do começo até a revisão, com o post m1 e a palavra "operis". */
async function walkToReview() {
  next();
  await addKeyword("operis");
  next();
  await waitFor(() => expect(currentStep()).toContain("Mensagem"));
  next();
  await waitFor(() => expect(currentStep()).toContain("Revisar"));
}

beforeEach(() => push.mockReset());
afterEach(() => vi.unstubAllGlobals());

describe("AutomationForm", () => {
  it("pede o post antes de continuar", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm()} />);
    next();

    expect(await screen.findByText("Escolha ao menos um post")).toBeInTheDocument();
    expect(currentStep()).toContain("Post");
  });

  it("pede a palavra antes de continuar", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();
    await waitFor(() => expect(currentStep()).toContain("Palavra"));
    next();

    expect(await screen.findByText("Informe ao menos uma palavra")).toBeInTheDocument();
    expect(currentStep()).toContain("Palavra");
  });

  it("percorre as quatro etapas e salva sem resposta pública", async () => {
    const sent = stubApi({ ...base, "POST /api/automations": { status: 201, body: { id: "a1" } } });
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    await walkToReview();

    save();
    expect(await screen.findByText("Dê um nome à automação")).toBeInTheDocument();
    expect(sent.map(({ call }) => call)).not.toContain("POST /api/automations");

    fireEvent.change(screen.getByLabelText("Nome da automação"), { target: { value: "Operis" } });
    save();

    await waitFor(() => expect(push).toHaveBeenCalledWith("/posts"));
    expect(sent.find(({ call }) => call === "POST /api/automations")?.body).toMatchObject({
      name: "Operis",
      keywords: ["operis"],
      mediaIds: ["m1"],
      publicReplies: [],
    });
  });

  it("Enter num campo avança a etapa em vez de salvar", async () => {
    const sent = stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();
    await addKeyword("operis");
    next();
    await waitFor(() => expect(currentStep()).toContain("Mensagem"));

    await userEvent.type(screen.getByLabelText("Link do produto"), "https://syncforge.com{Enter}");

    await waitFor(() => expect(currentStep()).toContain("Revisar"));
    expect(sent.map(({ call }) => call)).not.toContain("POST /api/automations");
  });

  it("Enter no campo de palavras inclui a palavra e fica na etapa", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();
    await addKeyword("operis");

    expect(screen.getByRole("button", { name: "Remover operis" })).toBeInTheDocument();
    expect(currentStep()).toContain("Palavra");
  });

  it("voltar mantém o que foi digitado", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();
    await addKeyword("operis");
    next();
    await waitFor(() => expect(currentStep()).toContain("Mensagem"));
    back();

    await waitFor(() => expect(currentStep()).toContain("Palavra"));
    expect(screen.getByRole("button", { name: "Remover operis" })).toBeInTheDocument();
  });

  it("leva de volta ao campo o conflito que só a API conhece", async () => {
    stubApi({
      ...base,
      "POST /api/automations": {
        status: 400,
        body: {
          detail: "Confira os campos destacados",
          errors: [{ field: "keywords", message: "“operis” já está ativa neste post" }],
        },
      },
    });
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    await walkToReview();
    fireEvent.change(screen.getByLabelText("Nome da automação"), { target: { value: "Operis" } });
    save();

    expect(await screen.findByText("“operis” já está ativa neste post")).toBeInTheDocument();
    expect(currentStep()).toContain("Palavra");
    expect(keywordField()).toBeInvalid();
    await waitFor(() => expect(keywordField()).toHaveFocus());
    expect(push).not.toHaveBeenCalled();
  });

  it("ao editar, deixa ir direto a qualquer etapa", async () => {
    stubApi({ ...base, "PUT /api/automations/a1": { body: saved } });
    renderScreen(<AutomationForm id="a1" initialValues={toForm(saved)} />);

    fireEvent.click(screen.getByRole("button", { name: "Mensagem" }));

    expect(currentStep()).toContain("Mensagem");
  });

  it("clique duplo em Continuar não salva sem passar pela revisão", async () => {
    const sent = stubApi({ ...base, "PUT /api/automations/a1": { body: saved } });
    renderScreen(<AutomationForm id="a1" initialValues={toForm(saved)} />);
    fireEvent.click(screen.getByRole("button", { name: "Mensagem" }));

    fireEvent.click(screen.getByRole("button", { name: "Continuar" }), { detail: 1 });
    await waitFor(() => expect(currentStep()).toContain("Revisar"));
    // O segundo clique cai onde o "Continuar" estava.
    fireEvent.click(screen.getByRole("button", { name: "Salvar automação" }), { detail: 2 });

    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(sent.map(({ call }) => call)).not.toContain("PUT /api/automations/a1");
    expect(push).not.toHaveBeenCalled();
  });

  it("leva o foco ao título da etapa nova", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();

    await waitFor(() =>
      expect(screen.getByRole("heading", { level: 2, name: "Palavra" })).toHaveFocus(),
    );
    back();
    await waitFor(() =>
      expect(screen.getByRole("heading", { level: 2, name: "Post" })).toHaveFocus(),
    );
  });

  it("põe o foco de novo no campo a cada tentativa com erro", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    await walkToReview();
    const name = screen.getByLabelText("Nome da automação");

    save();
    await waitFor(() => expect(name).toHaveFocus());
    screen.getByRole("button", { name: "Salvar automação" }).focus();
    save();
    await waitFor(() => expect(name).toHaveFocus());
  });

  it("ao criar, só deixa ir às etapas já visitadas", () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);

    expect(screen.getByRole("button", { name: "Revisar" })).toBeDisabled();
  });

  it("mostra na revisão o que foi escolhido, com atalho para alterar", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    await walkToReview();

    expect(screen.getByText("OPERIS", { selector: "dd" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Alterar palavra" }));
    expect(currentStep()).toContain("Palavra");
  });

  it("sem resposta no comentário, a prévia mostra só a DM", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();

    expect(await screen.findByText(/Oi, maria!/)).toBeInTheDocument();
    expect(screen.queryByTestId("resposta")).not.toBeInTheDocument();
  });

  it("responde no comentário com até 3 textos e salva", async () => {
    const sent = stubApi({ ...base, "POST /api/automations": { status: 201, body: { id: "a1" } } });
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();
    await addKeyword("operis");
    next();
    await waitFor(() => expect(currentStep()).toContain("Mensagem"));

    const add = () => fireEvent.click(screen.getByRole("button", { name: "Adicionar resposta" }));
    add();
    fireEvent.change(screen.getByLabelText("Resposta 1"), {
      target: { value: "Te chamei no direct, {username}!" },
    });
    add();
    add();
    expect(screen.queryByRole("button", { name: "Adicionar resposta" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Remover resposta 3" }));
    fireEvent.change(screen.getByLabelText("Resposta 2"), { target: { value: "Olha o direct!" } });

    expect(screen.getByTestId("resposta")).toHaveTextContent("Te chamei no direct, maria!");

    next();
    await waitFor(() => expect(currentStep()).toContain("Revisar"));
    expect(screen.getByText("Olha o direct!")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Nome da automação"), { target: { value: "Operis" } });
    save();

    await waitFor(() => expect(push).toHaveBeenCalledWith("/posts"));
    expect(sent.find(({ call }) => call === "POST /api/automations")?.body).toMatchObject({
      publicReplies: ["Te chamei no direct, {username}!", "Olha o direct!"],
    });
  });

  it("leva ao campo a resposta no comentário que a API recusou", async () => {
    stubApi({
      ...base,
      "POST /api/automations": {
        status: 400,
        body: {
          detail: "Confira os campos destacados",
          errors: [{ field: "publicReplies[0]", message: "Use até 300 caracteres por resposta" }],
        },
      },
    });
    renderScreen(<AutomationForm initialValues={{ ...emptyForm("m1"), publicReplies: ["Oi"] }} />);
    await walkToReview();
    fireEvent.change(screen.getByLabelText("Nome da automação"), { target: { value: "Operis" } });
    save();

    expect(await screen.findByText("Use até 300 caracteres por resposta")).toBeInTheDocument();
    expect(currentStep()).toContain("Mensagem");
    await waitFor(() => expect(screen.getByLabelText("Resposta 1")).toHaveFocus());
  });

  it("ao remover uma resposta, o foco vai para o botão de adicionar", async () => {
    stubApi(base);
    renderScreen(
      <AutomationForm initialValues={{ ...emptyForm("m1"), publicReplies: ["Oi", "Olá"] }} />,
    );
    next();
    await addKeyword("operis");
    next();
    await waitFor(() => expect(currentStep()).toContain("Mensagem"));

    fireEvent.click(screen.getByRole("button", { name: "Remover resposta 1" }));

    expect(screen.getByLabelText("Resposta 1")).toHaveValue("Olá");
    await waitFor(() =>
      expect(screen.getByRole("button", { name: "Adicionar resposta" })).toHaveFocus(),
    );
  });

  it("não deixa uma resposta no comentário passar de 300 caracteres", async () => {
    stubApi(base);
    renderScreen(
      <AutomationForm initialValues={{ ...emptyForm("m1"), publicReplies: ["x".repeat(301)] }} />,
    );
    next();
    await addKeyword("operis");
    next();
    await waitFor(() => expect(currentStep()).toContain("Mensagem"));
    next();

    expect(await screen.findByText("Use até 300 caracteres por resposta")).toBeInTheDocument();
    expect(currentStep()).toContain("Mensagem");
  });

  it("ao editar, mostra as respostas já gravadas", async () => {
    stubApi(base);
    renderScreen(
      <AutomationForm
        id="a1"
        initialValues={toForm({ ...saved, publicReplies: ["Te chamei no direct!"] })}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Mensagem" }));

    expect(await screen.findByLabelText("Resposta 1")).toHaveValue("Te chamei no direct!");
  });

  it("só diz que um post foi apagado depois de carregar os posts, e deixa tirá-lo", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("apagado")} />);
    expect(screen.queryByText(/apagado do Instagram/)).not.toBeInTheDocument();

    expect(await screen.findByText(/1 post desta automação foi apagado/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Tirar da automação" }));
    expect(screen.queryByText(/apagado do Instagram/)).not.toBeInTheDocument();
  });

  it("avisa quando os posts não carregam, sem dizer que foram apagados", async () => {
    stubApi({
      ...base,
      "GET /api/posts": { status: 502, body: { detail: "A API não respondeu." } },
    });
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    expect(await screen.findByText(/Não foi possível carregar os posts/)).toBeInTheDocument();
    expect(screen.queryByText(/apagado do Instagram/)).not.toBeInTheDocument();
  });

  it("mostra a prévia da API e avisa quando passa do limite", async () => {
    stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    next();
    await addKeyword("operis");
    next();

    expect(
      await screen.findByText(/Passou do limite do Instagram em 10 bytes/),
    ).toBeInTheDocument();
  });
});
