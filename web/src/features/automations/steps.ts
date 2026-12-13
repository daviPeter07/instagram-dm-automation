import type { AutomationForm } from "./schema";

type Step = { id: string; title: string; description: string; fields: (keyof AutomationForm)[] };

/** As etapas do formulário e os campos que cada uma confere antes de deixar avançar. */
export const STEPS = [
  {
    id: "post",
    title: "Post",
    description: "Em qual post a palavra vale.",
    fields: ["target", "mediaIds"],
  },
  {
    id: "keyword",
    title: "Palavra",
    description: "O que a pessoa comenta para receber a DM.",
    fields: ["keywords", "matchType"],
  },
  {
    id: "message",
    title: "Mensagem",
    description: "O que chega no direct de quem comentou e, se quiser, a resposta no comentário.",
    fields: [
      "dmText",
      "productUrl",
      "whatsappNumber",
      "whatsappMessage",
      "utmSource",
      "utmMedium",
      "utmCampaign",
      "publicReplies",
    ],
  },
  {
    id: "review",
    title: "Revisar",
    description: "Confira, dê um nome e salve.",
    fields: ["name", "active"],
  },
] as const satisfies readonly Step[];

export const LAST_STEP = STEPS.length - 1;

/** Etapa onde o campo aparece. Campo desconhecido vai para a revisão, onde o erro geral é mostrado. */
export function stepOfField(field: string) {
  // A API aponta um item da lista como "publicReplies[0]".
  const name = field.replace(/[[.].*$/, "");
  const index = STEPS.findIndex((step) => (step.fields as readonly string[]).includes(name));
  return index === -1 ? LAST_STEP : index;
}
