import { fireEvent, screen, waitFor } from "@testing-library/react";

import { renderScreen, stubApi } from "@/test/render";

import { emptyForm } from "../schema";
import { AutomationForm } from "./automation-form";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));

const base = {
  "GET /api/posts": { body: { posts: [], generalAutomations: [] } },
  "POST /api/automations/dm-preview": {
    body: { text: "Oi, maria! https://syncforge.com.br", bytes: 1010, maxBytes: 1000 },
  },
};

function fill() {
  fireEvent.change(screen.getByLabelText("Nome da automação"), { target: { value: "Operis" } });
  const keyword = screen.getByLabelText("Palavras que disparam a resposta");
  fireEvent.change(keyword, { target: { value: "operis" } });
  fireEvent.keyDown(keyword, { key: "Enter" });
}
const save = () => fireEvent.click(screen.getByRole("button", { name: "Salvar automação" }));

beforeEach(() => push.mockReset());
afterEach(() => vi.unstubAllGlobals());

describe("AutomationForm", () => {
  it("aponta o que falta sem chamar a API", async () => {
    const sent = stubApi(base);
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    save();

    expect(await screen.findByText("Dê um nome à automação")).toBeInTheDocument();
    expect(screen.getByText("Informe ao menos uma palavra")).toBeInTheDocument();
    expect(sent.map(({ call }) => call)).not.toContain("POST /api/automations");
  });

  it("salva a automação do post e volta para a grade", async () => {
    const sent = stubApi({ ...base, "POST /api/automations": { status: 201, body: { id: "a1" } } });
    renderScreen(<AutomationForm initialValues={emptyForm("m1")} />);
    fill();
    save();

    await waitFor(() => expect(push).toHaveBeenCalledWith("/posts"));
    expect(sent.find(({ call }) => call === "POST /api/automations")?.body).toMatchObject({
      name: "Operis",
      keywords: ["operis"],
      mediaIds: ["m1"],
      publicReplies: ["Te mandei no direct!"],
    });
  });

  it("mostra no campo o conflito que só a API conhece", async () => {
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
    fill();
    save();

    expect(await screen.findByText("“operis” já está ativa neste post")).toBeInTheDocument();
    expect(screen.getByLabelText("Palavras que disparam a resposta")).toBeInvalid();
    expect(screen.getByLabelText("Palavras que disparam a resposta")).toHaveFocus();
    expect(push).not.toHaveBeenCalled();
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
    expect(await screen.findByText(/Oi, maria!/)).toBeInTheDocument();
    expect(screen.getByText(/Passou do limite do Instagram em 10 bytes/)).toBeInTheDocument();
  });
});
