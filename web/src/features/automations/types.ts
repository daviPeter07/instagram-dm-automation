export type Automation = {
  id: string;
  name: string;
  active: boolean;
  matchType: "EXACT" | "CONTAINS";
  target: "ALL_MEDIA" | "SPECIFIC_MEDIA";
  mediaIds: string[];
  keywords: string[];
  publicReplies: string[];
  dmText: string;
  productUrl?: string;
  utmSource?: string;
  utmMedium?: string;
  utmCampaign?: string;
  whatsappNumber?: string;
  whatsappMessage?: string;
};

export type AutomationInput = Omit<Automation, "id">;

export type DmPreview = { text: string; bytes: number; maxBytes: number };
