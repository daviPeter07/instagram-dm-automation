// @vitest-environment node
import { GET, POST } from "./route";

vi.mock("@/lib/env", () => ({ serverEnv: { API_INTERNAL_URL: "http://api:8080" } }));

const upstream = vi.fn<typeof fetch>();
const context = (...path: string[]) => ({ params: Promise.resolve({ path }) });

beforeEach(() => {
  upstream.mockReset();
  vi.stubGlobal("fetch", upstream);
});
afterEach(() => vi.unstubAllGlobals());

describe("proxy do painel", () => {
  it("repassa corpo, status e resposta da API", async () => {
    upstream.mockResolvedValue(Response.json({ id: "a1" }, { status: 201 }));

    const response = await POST(
      new Request("http://painel/api/automations", { method: "POST", body: '{"name":"x"}' }),
      context("automations"),
    );

    const [url, init] = upstream.mock.calls[0]!;
    expect(String(url)).toBe("http://api:8080/api/automations");
    expect(init).toMatchObject({ method: "POST", body: '{"name":"x"}' });
    expect(response.status).toBe(201);
    expect(await response.json()).toEqual({ id: "a1" });
  });

  it("repassa a query string para a Visão geral", async () => {
    upstream.mockResolvedValue(Response.json({}));

    await GET(
      new Request("http://painel/api/dashboard?days=7&zone=America%2FManaus"),
      context("dashboard"),
    );

    expect(String(upstream.mock.calls[0]![0])).toBe(
      "http://api:8080/api/dashboard?days=7&zone=America%2FManaus",
    );
  });

  it.each([[["actuator", "health"]], [["posts", "..", "..", "actuator"]], [["posts", "a/b"]]])(
    "recusa o caminho %j sem chamar a API",
    async (path) => {
      const response = await GET(new Request("http://painel/api"), context(...path));
      expect(response.status).toBe(404);
      expect(upstream).not.toHaveBeenCalled();
    },
  );

  it("recusa chamadas vindas de outro site", async () => {
    const response = await POST(
      new Request("http://painel/api/posts/sync", {
        method: "POST",
        headers: { "Sec-Fetch-Site": "cross-site" },
      }),
      context("posts", "sync"),
    );
    expect(response.status).toBe(403);
    expect(upstream).not.toHaveBeenCalled();
  });

  it("responde 502 com explicação quando a API está fora do ar", async () => {
    upstream.mockRejectedValue(new TypeError("fetch failed"));
    const response = await GET(new Request("http://painel/api/posts"), context("posts"));
    expect(response.status).toBe(502);
    expect(await response.json()).toMatchObject({ detail: expect.stringContaining("API") });
  });
});
