import { automationSchema, emptyForm, toForm, toInput } from "./schema";
import type { Automation } from "./types";

const saved: Automation = {
  id: "a1",
  name: "Operis",
  active: true,
  matchType: "CONTAINS",
  target: "SPECIFIC_MEDIA",
  mediaIds: ["m1"],
  keywords: ["operis"],
  publicReplies: ["Te mandei no direct!"],
  dmText: "Oi!",
};

describe("formulário de automação", () => {
  it("não inventa UTM ao editar uma automação que não tem", () => {
    const form = toForm(saved);
    expect(form.utmSource).toBe("");
    expect(form.utmMedium).toBe("");
    expect(form.publicReplies).toEqual(["Te mandei no direct!"]);
  });

  it("mantém as respostas públicas já gravadas e envia o WhatsApp sem máscara", () => {
    const input = toInput({ ...toForm(saved), whatsappNumber: "+55 (92) 99999-9999" });
    expect(input.publicReplies).toEqual(["Te mandei no direct!"]);
    expect(input.whatsappNumber).toBe("5592999999999");
  });

  it("descarta os posts escolhidos quando vale para todos", () => {
    expect(toInput({ ...toForm(saved), target: "ALL_MEDIA" }).mediaIds).toEqual([]);
  });

  it("exige nome e palavra, e começa pausada", () => {
    const form = emptyForm("m1");
    const result = automationSchema.safeParse(form);
    const fields = result.error?.issues.map((issue) => issue.path[0]);
    expect(fields).toEqual(["name", "keywords"]);
    expect(form.active).toBe(false);
    expect(form.publicReplies).toEqual([]);
  });

  it("exige ao menos um post quando vale para posts escolhidos", () => {
    const result = automationSchema.safeParse({ ...emptyForm(), name: "x", keywords: ["a"] });
    expect(result.error?.issues.map((issue) => [issue.path[0], issue.message])).toEqual([
      ["mediaIds", "Escolha ao menos um post"],
    ]);
  });
});
