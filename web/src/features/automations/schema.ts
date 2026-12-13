import { z } from "zod";

import type { Automation, AutomationInput } from "./types";

/** Só o que dá para conferir sem a API. Conflitos, posts apagados e tamanho da DM são validados por ela. */
export const automationSchema = z
  .object({
    name: z.string().trim().min(1, "Dê um nome à automação").max(80, "Use até 80 caracteres"),
    active: z.boolean(),
    matchType: z.enum(["EXACT", "CONTAINS"]),
    target: z.enum(["ALL_MEDIA", "SPECIFIC_MEDIA"]),
    mediaIds: z.array(z.string()),
    keywords: z
      .array(z.string())
      .min(1, "Informe ao menos uma palavra")
      .max(10, "Informe até 10 palavras"),
    // Fora da tela: a resposta pública saiu do painel, mas as já gravadas são mantidas ao editar.
    publicReplies: z.array(z.string()),
    dmText: z.string().trim().min(1, "Escreva o texto da DM"),
    productUrl: z.string(),
    utmSource: z.string(),
    utmMedium: z.string(),
    utmCampaign: z.string(),
    whatsappNumber: z.string(),
    whatsappMessage: z.string(),
  })
  .superRefine((form, context) => {
    if (form.target === "SPECIFIC_MEDIA" && form.mediaIds.length === 0) {
      context.addIssue({ code: "custom", path: ["mediaIds"], message: "Escolha ao menos um post" });
    }
  });

export type AutomationForm = z.infer<typeof automationSchema>;

export function emptyForm(mediaId?: string): AutomationForm {
  return {
    name: "",
    active: false,
    matchType: "CONTAINS",
    target: "SPECIFIC_MEDIA",
    mediaIds: mediaId ? [mediaId] : [],
    keywords: [],
    publicReplies: [],
    dmText:
      "Oi, {username}! Aqui está o link que você pediu.\n\nEsta é uma mensagem automática da SyncForge.",
    productUrl: "",
    utmSource: "instagram",
    utmMedium: "dm",
    utmCampaign: "",
    whatsappNumber: "",
    whatsappMessage: "",
  };
}

export function toForm(automation: Automation): AutomationForm {
  return {
    name: automation.name,
    active: automation.active,
    matchType: automation.matchType,
    target: automation.target,
    mediaIds: automation.mediaIds,
    keywords: automation.keywords,
    publicReplies: automation.publicReplies,
    dmText: automation.dmText,
    productUrl: automation.productUrl ?? "",
    utmSource: automation.utmSource ?? "",
    utmMedium: automation.utmMedium ?? "",
    utmCampaign: automation.utmCampaign ?? "",
    whatsappNumber: automation.whatsappNumber ?? "",
    whatsappMessage: automation.whatsappMessage ?? "",
  };
}

export function toInput(form: AutomationForm): AutomationInput {
  return {
    ...form,
    mediaIds: form.target === "ALL_MEDIA" ? [] : form.mediaIds,
    publicReplies: form.publicReplies.filter((reply) => reply.trim()),
    whatsappNumber: form.whatsappNumber.replace(/\D/g, ""),
  };
}
