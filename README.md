# Automação Instagram comentário → DM · SyncForge

🇧🇷 **Português** · [🇺🇸 English](#english)

Automação de Instagram comentário → DM pela API oficial da Meta. Quando alguém comenta a palavra-chave num post ou reel, o sistema responde publicamente e envia **uma única** DM com link e WhatsApp. Por SyncForge.

O design completo está em [`docs/superpowers/specs/2026-12-12-automacao-instagram-design.md`](docs/superpowers/specs/2026-12-12-automacao-instagram-design.md).

## Estrutura

| Pasta | O quê | Stack |
|---|---|---|
| `api/` | API, webhook da Meta e worker da fila | Java 25, Spring Boot 4.2, Spring Modulith, PostgreSQL, Flyway |
| `web/` | Painel | Next.js 16, React 19, TanStack Query, nuqs, Tailwind 4, shadcn/Base UI |

### Módulos da API

Monólito modular: cada pacote em `com.syncforge.automation` é um módulo. A raiz do módulo é o que os outros podem usar; as subpastas são internas. O Spring Modulith confere isso nos testes.

| Subpasta | O quê |
|---|---|
| `controller` | Entrada HTTP, sem regra de negócio |
| `usecase` | Uma ação do sistema por classe |
| `service` | Lógica reutilizada pelos casos de uso |
| `repository` | Acesso ao banco (Spring Data JPA) |
| `entity` | Entidades JPA |
| `dto` | Entrada e saída de controllers e casos de uso |
| `mapper` | Conversão entre entidade e DTO |
| `client` | Chamadas a serviços externos |
| `worker` | Jobs da fila e tarefas agendadas |
| `exception` | Erros de negócio do módulo |
| `config` | Propriedades e inicialização |

Cada módulo só tem as subpastas de que precisa.

## Como rodar

Tudo junto (banco + API + worker + painel):

```bash
docker compose up --build
```

- Painel: http://localhost:3000
- API: http://localhost:8080/actuator/health

Só a API e o banco: `cd api && docker compose up --build`
Só o painel (com a API já rodando): `cd web && docker compose up --build`

### Desenvolvimento sem Docker

Cada bloco parte da raiz do projeto, em um terminal próprio.

```bash
# API (precisa de um Postgres; o compose da api sobe um)
cd api
cp .env.example .env
docker compose up -d db
(set -a; source .env; ./mvnw spring-boot:run)
```

```bash
# Worker da fila
cd api
(set -a; source .env; SPRING_PROFILES_ACTIVE=worker PORT=8081 ./mvnw spring-boot:run)
```

```bash
# Painel
cd web
cp .env.example .env.local
npm install
npm run dev
```

Testes: `cd api && ./mvnw verify` (usa Testcontainers, precisa de Docker) · `cd web && npm test`

## Conta do Instagram

Preencha as quatro variáveis `META_*` em `api/.env` (veja `api/.env.example`) e recrie a API com `docker compose up -d api`. Um `docker compose restart` não lê as variáveis novas. O token é gravado criptografado no banco.

Para trocá-lo, mude `META_ACCESS_TOKEN` e `META_TOKEN_ISSUED_AT` e recrie a API de novo. Um token mais antigo que o do banco é ignorado.

## Painel

- **Posts:** os posts da conta, buscados ao conectar, de hora em hora e pelo botão "Atualizar posts". Clique em um para definir palavra-chave, respostas públicas, texto da DM, link e WhatsApp.
- **Automações:** todas as configurações, com o botão de ativar ou pausar. Uma automação vale para posts escolhidos ou para todos; a do post específico tem prioridade.

A busca de posts roda no worker, então ele precisa estar no ar. O envio das respostas chega na fase 2B.

## Produção

Só o Caddy fica exposto. Ele cuida do HTTPS e pede senha em tudo, menos no webhook e nas páginas públicas.

```bash
cp .env.prod.example .env.prod   # preencha os valores
docker compose -f compose.prod.yaml --env-file .env.prod up --build -d
scripts/smoke-proxy.sh https://seu-dominio usuario senha
```

Depois de mudar o `.env.prod`, rode o mesmo `up` de novo. Se mudar só o `deploy/Caddyfile`, reinicie o serviço `caddy`.

Guarde uma cópia de `TOKEN_ENCRYPTION_KEY`: sem ela o token gravado não pode ser lido.

---

## English

Instagram comment-to-DM automation built on Meta's official API. When someone comments a keyword on a post or reel, it replies publicly and sends a one-time DM with a link and WhatsApp. By SyncForge.

- `api/`: API, Meta webhook and queue worker (Java 25, Spring Boot 4.2, Spring Modulith, PostgreSQL, Flyway)
- `web/`: admin panel (Next.js 16, React 19, TanStack Query, nuqs, Tailwind 4)

### API modules

Modular monolith: each package under `com.syncforge.automation` is a module. Other modules may only use what sits at its root; subpackages (`controller`, `usecase`, `service`, `repository`, `entity`, `dto`, `mapper`, `client`, `worker`, `exception`, `config`) are internal and created only when needed. Spring Modulith enforces this in the tests.

### Running

```bash
docker compose up --build          # database, API, worker and panel
cd api && ./mvnw verify            # API tests (needs Docker)
cd web && npm test                 # panel tests
```

### Instagram account

Fill in the four `META_*` variables in `api/.env` (see `api/.env.example`) and recreate the API with `docker compose up -d api`. `docker compose restart` does not pick up new variables. The token is stored encrypted.

To replace it, change `META_ACCESS_TOKEN` and `META_TOKEN_ISSUED_AT` and recreate the API again. A token older than the stored one is ignored.

### Panel

- **Posts:** the account's posts, fetched on connect, every hour and through the "Atualizar posts" button. Click one to set its keyword, public replies, DM text, link and WhatsApp.
- **Automações:** every configuration, with an on/off switch. An automation covers chosen posts or all of them; the one set on a specific post wins.

Posts are fetched by the worker, so it must be running. Sending the replies arrives in phase 2B.

### Production

Only Caddy is exposed. It handles HTTPS and asks for a password on everything except the webhook and the public pages.

```bash
cp .env.prod.example .env.prod   # fill in the values
docker compose -f compose.prod.yaml --env-file .env.prod up --build -d
scripts/smoke-proxy.sh https://your-domain user password
```

After changing `.env.prod`, run the same `up` again. If you only change `deploy/Caddyfile`, restart the `caddy` service.

Keep a copy of `TOKEN_ENCRYPTION_KEY`: the stored token cannot be read without it.
