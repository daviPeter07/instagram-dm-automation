import { serverEnv } from "@/lib/env";

/** Só segue para a tela de login da própria Meta. */
const META_LOGIN = "https://www.facebook.com/";

export const dynamic = "force-dynamic";

function redirect(location: string | URL) {
  return new Response(null, {
    status: 303,
    headers: { Location: String(location), "Cache-Control": "no-store" },
  });
}

/**
 * Botão "Conectar Instagram": pede à API um endereço de login (com um state de uso único) e leva o navegador até
 * a Meta. Fica atrás da senha do painel, como o resto do painel.
 */
export async function GET() {
  // Endereço relativo: atrás do Caddy, request.url aponta para o servidor interno do Next.
  const failed = (reason: string) => redirect(`/conta?instagram=erro&motivo=${reason}`);
  try {
    const response = await fetch(new URL("/api/instagram/login", serverEnv.API_INTERNAL_URL), {
      method: "POST",
      headers: { Accept: "application/json" },
      cache: "no-store",
      signal: AbortSignal.timeout(15_000),
    });
    if (response.status === 503) return failed("nao-configurado");
    if (!response.ok) return failed("api");
    const { url } = (await response.json()) as { url?: unknown };
    if (typeof url !== "string" || !url.startsWith(META_LOGIN)) return failed("api");
    return redirect(url);
  } catch {
    return failed("api");
  }
}
