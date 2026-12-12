# Automação Instagram comentário → DM · SyncForge

🇧🇷 **Português** · [🇺🇸 English](#english)

Automação de Instagram comentário → DM pela API oficial da Meta. Quando alguém comenta a palavra-chave num post ou reel, o sistema responde publicamente e envia **uma única** DM com link e WhatsApp. Por SyncForge.

O design completo está em [`docs/superpowers/specs/2026-12-12-automacao-instagram-design.md`](docs/superpowers/specs/2026-12-12-automacao-instagram-design.md).

## Estrutura

| Pasta | O quê | Stack |
|---|---|---|
| `api/` | API, webhook da Meta e worker da fila | Java 25, Spring Boot 4.2, PostgreSQL, Flyway |
| `web/` | Painel | Next.js 16, React 19, TanStack Query, nuqs, Tailwind 4, shadcn/Base UI |

## Como rodar

Tudo junto (banco + API + painel):

```bash
docker compose up --build
```

- Painel: http://localhost:3000
- API: http://localhost:8080/actuator/health

Só a API e o banco: `cd api && docker compose up --build`
Só o painel (com a API já rodando): `cd web && docker compose up --build`

### Desenvolvimento sem Docker

```bash
# API (precisa de um Postgres; o compose da api sobe um)
cd api && docker compose up -d db && mvn spring-boot:run

# Painel
cd web && cp .env.example .env.local && npm install && npm run dev
```

Testes: `cd api && mvn verify` (usa Testcontainers, precisa de Docker) · `cd web && npm test`

---

## English

Instagram comment-to-DM automation built on Meta's official API. When someone comments a keyword on a post or reel, it replies publicly and sends a one-time DM with a link and WhatsApp. By SyncForge.

- `api/`: API, Meta webhook and queue worker (Java 25, Spring Boot 4.2, PostgreSQL, Flyway)
- `web/`: admin panel (Next.js 16, React 19, TanStack Query, nuqs, Tailwind 4)

Run everything with `docker compose up --build`. See the Portuguese section for details.
