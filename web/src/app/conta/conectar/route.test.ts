// @vitest-environment node
import { GET } from "./route";

vi.mock("@/lib/env", () => ({ serverEnv: { API_INTERNAL_URL: "http://api:8080" } }));

const upstream = vi.fn<typeof fetch>();

beforeEach(() => {
  upstream.mockReset();
  vi.stubGlobal("fetch", upstream);
});
afterEach(() => vi.unstubAllGlobals());

const request = () => new Request("http://painel/conta/conectar");

describe("Conectar Instagram", () => {
  it("pede o endereço de login à API e leva o navegador até a Meta", async () => {
    const login = "https://www.facebook.com/dialog/oauth?client_id=1&state=abc";
    upstream.mockResolvedValue(Response.json({ url: login }));

    const response = await GET(request());

    const [url, init] = upstream.mock.calls[0]!;
    expect(String(url)).toBe("http://api:8080/api/instagram/login");
    expect(init).toMatchObject({ method: "POST" });
    expect(response.status).toBe(303);
    expect(response.headers.get("location")).toBe(login);
    expect(response.headers.get("cache-control")).toBe("no-store");
  });

  it("volta para a tela Conta quando o login não está configurado", async () => {
    upstream.mockResolvedValue(Response.json({ status: 503 }, { status: 503 }));

    const response = await GET(request());

    expect(response.status).toBe(303);
    expect(response.headers.get("location")).toBe(
      "http://painel/conta?instagram=erro&motivo=nao-configurado",
    );
  });

  it("volta para a tela Conta quando a API não responde", async () => {
    upstream.mockRejectedValue(new TypeError("fetch failed"));

    const response = await GET(request());

    expect(response.headers.get("location")).toBe("http://painel/conta?instagram=erro&motivo=api");
  });

  it("não segue um endereço que não seja da Meta", async () => {
    upstream.mockResolvedValue(Response.json({ url: "https://golpe.exemplo/login" }));

    const response = await GET(request());

    expect(response.headers.get("location")).toBe("http://painel/conta?instagram=erro&motivo=api");
  });
});
