import "server-only";

import { z } from "zod";

const serverEnvSchema = z.object({
  API_INTERNAL_URL: z.url().default("http://localhost:8080"),
});

export const serverEnv = serverEnvSchema.parse({
  API_INTERNAL_URL: process.env.API_INTERNAL_URL,
});
