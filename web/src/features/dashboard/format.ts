const number = new Intl.NumberFormat("pt-BR");
const day = new Intl.DateTimeFormat("pt-BR", { day: "numeric", month: "short", timeZone: "UTC" });
const longDay = new Intl.DateTimeFormat("pt-BR", { dateStyle: "long", timeZone: "UTC" });

export const formatNumber = (value: number) => number.format(value);

/** Diferença para o período anterior, em palavras. */
export function formatChange(current: number, previous: number) {
  const difference = current - previous;
  if (difference === 0) return "igual ao período anterior";
  const sign = difference > 0 ? "+" : "−";
  return `${sign}${number.format(Math.abs(difference))} em relação ao período anterior`;
}

// A API manda o dia já no fuso certo; ler como UTC evita que ele mude de dia aqui.
const asUtc = (iso: string) => new Date(`${iso}T00:00:00Z`);

/** "12 dez", para o eixo do gráfico. */
export function shortDay(iso: string) {
  const parts = day.formatToParts(asUtc(iso));
  const dayOfMonth = parts.find((part) => part.type === "day")?.value;
  const month = parts.find((part) => part.type === "month")?.value.replace(".", "");
  return `${dayOfMonth} ${month}`;
}

/** "12 de dezembro de 2026", para a dica do gráfico. */
export const fullDay = (iso: string) => longDay.format(asUtc(iso));
