import { STEPS, stepOfField } from "./steps";

describe("etapas do formulário", () => {
  it("são quatro, na ordem do fluxo", () => {
    expect(STEPS.map((step) => step.title)).toEqual(["Post", "Palavra", "Mensagem", "Revisar"]);
  });

  it("acham a etapa de cada campo", () => {
    expect(stepOfField("mediaIds")).toBe(0);
    expect(stepOfField("keywords")).toBe(1);
    expect(stepOfField("utmCampaign")).toBe(2);
    expect(stepOfField("name")).toBe(3);
  });

  it("mandam campo desconhecido para a revisão", () => {
    expect(stepOfField("xyz")).toBe(3);
  });
});
