import { ApiProblem, toProblem } from "./problem";

type Options = { method?: "GET" | "POST" | "PUT" | "PATCH"; body?: unknown; signal?: AbortSignal };

/** Chamada do navegador ao servidor do Next, que repassa para a API. */
export async function api<T>(path: string, { method = "GET", body, signal }: Options = {}) {
  let response: Response;
  try {
    response = await fetch(`/api${path}`, {
      method,
      signal,
      headers: body === undefined ? undefined : { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (error) {
    if (signal?.aborted) throw error;
    throw new ApiProblem(0, "Sem conexão com o servidor. Confira sua internet.");
  }
  if (!response.ok) throw await toProblem(response);

  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}
