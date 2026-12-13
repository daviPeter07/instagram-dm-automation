export type AutomationSummary = { id: string; name: string; active: boolean; keywords: string[] };

export type Post = {
  mediaId: string;
  caption?: string;
  mediaType: string;
  imageUrl?: string;
  permalink: string;
  publishedAt: string;
  automations: AutomationSummary[];
};

export type Account = {
  username: string;
  connected: boolean;
  lastError?: string;
  lastSyncedAt?: string;
};

export type PostsResponse = {
  account?: Account;
  posts: Post[];
  generalAutomations: AutomationSummary[];
};
