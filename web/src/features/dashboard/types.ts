export type Totals = {
  dmsSent: number;
  peopleReached: number;
  failures: number;
  matchedComments: number;
};

export type Day = { date: string; dmsSent: number; failures: number };

export type AutomationActivity = {
  automationId: string;
  matchedComments: number;
  dmsSent: number;
  failures: number;
};

/** Resposta de GET /api/dashboard. Datas no formato AAAA-MM-DD, no fuso pedido. */
export type DashboardResponse = {
  from: string;
  to: string;
  totals: Totals;
  previous: Totals;
  daily: Day[];
  byAutomation: AutomationActivity[];
};

export const PERIODS = [7, 30, 90] as const;
export type Period = (typeof PERIODS)[number];
