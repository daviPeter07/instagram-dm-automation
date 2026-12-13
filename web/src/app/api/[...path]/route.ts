import { serverEnv } from "@/lib/env";

type Context = { params: Promise<{ path: string[] }> };

const RESOURCES = new Set(["posts", "automations", "dashboard"]);
const SEGMENT = /^[\w-]+$/;

function problem(status: number, detail: string) {
  return Response.json({ status, detail }, { status });
}

/**
 * Único caminho do navegador até a API Java, e só para os recursos do painel.
 * O resto da API (actuator, por exemplo) não passa por aqui.
 */
async function forward(request: Request, { params }: Context) {
  const { path } = await params;
  if (!RESOURCES.has(path[0] ?? "") || !path.every((segment) => SEGMENT.test(segment))) {
    return problem(404, "Endereço não encontrado.");
  }
  // O navegador manda a senha do painel sozinho; outro site não pode se aproveitar disso.
  if (request.headers.get("sec-fetch-site") === "cross-site") {
    return problem(403, "Chamada de outro site recusada.");
  }

  const body = request.method === "GET" ? undefined : await request.text();
  try {
    const target = new URL(`/api/${path.join("/")}`, serverEnv.API_INTERNAL_URL);
    target.search = new URL(request.url).search;
    const response = await fetch(target, {
      method: request.method,
      headers: {
        Accept: "application/json",
        ...(body ? { "Content-Type": "application/json" } : {}),
      },
      body: body || undefined,
      cache: "no-store",
      signal: AbortSignal.timeout(15_000),
    });
    return new Response(response.body, {
      status: response.status,
      headers: { "Content-Type": response.headers.get("Content-Type") ?? "application/json" },
    });
  } catch {
    return problem(502, "A API não respondeu. Confira se ela está no ar.");
  }
}

export { forward as GET, forward as PATCH, forward as POST, forward as PUT };
