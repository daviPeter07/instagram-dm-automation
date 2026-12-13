import { formatChange, shortDay } from "./format";

describe("formatChange", () => {
  it.each([
    [12, 9, "+3 em relação ao período anterior"],
    [7, 9, "−2 em relação ao período anterior"],
    [5, 5, "igual ao período anterior"],
    [4, 0, "+4 em relação ao período anterior"],
  ])("%i contra %i", (current, previous, text) => {
    expect(formatChange(current, previous)).toBe(text);
  });
});

describe("shortDay", () => {
  it("mostra o dia da data, sem mudar de dia pelo fuso", () => {
    expect(shortDay("2026-12-12")).toBe("12 dez");
    expect(shortDay("2026-01-01")).toBe("1 jan");
  });
});
