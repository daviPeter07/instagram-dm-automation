import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import { NuqsTestingAdapter } from "nuqs/adapters/testing";
import type { ReactElement } from "react";

export function renderScreen(screen: ReactElement, searchParams = "") {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <NuqsTestingAdapter searchParams={searchParams} hasMemory>
        {screen}
      </NuqsTestingAdapter>
    </QueryClientProvider>,
  );
}

type Reply = { status?: number; body?: unknown };

/** Responde por "MÉTODO /caminho" e guarda o que foi enviado. */
export function stubApi(replies: Record<string, Reply>) {
  const sent: { call: string; body: unknown }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string, init?: RequestInit) => {
      const call = `${init?.method ?? "GET"} ${url}`;
      sent.push({ call, body: init?.body ? JSON.parse(init.body as string) : undefined });
      const reply = replies[call];
      if (!reply) throw new Error(`Chamada inesperada: ${call}`);
      return new Response(reply.body === undefined ? null : JSON.stringify(reply.body), {
        status: reply.status ?? 200,
      });
    }),
  );
  return sent;
}
