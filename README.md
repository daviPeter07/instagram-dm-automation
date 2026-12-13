# Automação Instagram comentário → DM · SyncForge

[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6db33f)
![Next.js 16](https://img.shields.io/badge/Next.js-16-black)

🇧🇷 **Português** · [🇺🇸 English](#english)

Automação de Instagram comentário → DM pela API oficial da Meta. Quando alguém comenta a palavra-chave num post ou reel, o sistema envia **uma única** DM para quem comentou, com a mensagem que você escreveu para aquela automação. Link do produto, WhatsApp e uma resposta pública embaixo do comentário são opcionais. Por SyncForge.

**Sumário:** [Como funciona](#como-funciona) · [Status](#status) · [Estrutura](#estrutura) · [Como rodar](#como-rodar) · [Variáveis de ambiente](#variáveis-de-ambiente) · [Conta do Instagram](#conta-do-instagram) · [Painel](#painel) · [Produção](#produção) · [Licença](#licença)

## Como funciona

```
comentário no post ──► webhook da Meta ──► fila (Postgres) ──► worker ──► DM única com a sua mensagem
                                                                 └──► resposta no comentário (opcional, depois da DM)
```

1. Você cadastra no painel uma automação, em 4 etapas: post, palavra-chave, mensagem da DM (texto livre, com link e WhatsApp opcionais, e uma resposta no comentário, também opcional) e revisão.
2. A Meta avisa a API pelo webhook a cada comentário novo.
3. A API coloca o trabalho numa fila guardada no próprio Postgres; o worker processa com retry.
4. Se o comentário tem a palavra-chave e a pessoa ainda não recebeu a DM daquela automação, o worker manda a DM. Se a automação tiver resposta no comentário, ela sai embaixo do comentário depois que a DM for entregue; com mais de um texto, cada pessoa recebe um deles, sorteado.

## Status

| | |
|---|---|
| ✅ Pronto | Webhook, DM e resposta no comentário testados com a conta real (13/12/2026), conexão da conta, busca de posts, webhook de comentários, casamento da palavra-chave, regra da primeira vez, envio da DM e resposta no comentário depois dela, painel com menu lateral e Visão geral (números e gráficos), cadastro de automações em etapas com prévia da DM, ativar/pausar, fila com worker, deploy com HTTPS e senha |
| 📋 Depois | Tela de leads, avisos de token expirando e de falhas, endpoints internos |

## Estrutura

| Pasta | O quê | Stack |
|---|---|---|
| `api/` | API, webhook da Meta e worker da fila | Java 25, Spring Boot 4.2, Spring Modulith, PostgreSQL, Flyway |
| `web/` | Painel | Next.js 16, React 19, TanStack Query, nuqs, Tailwind 4, shadcn/Base UI |
| `deploy/` | Configuração do Caddy (produção) | Caddy 2 |
| `scripts/` | Testes de fumaça do proxy | Bash |

### Módulos da API

Monólito modular: cada pacote em `com.syncforge.automation` é um módulo. A raiz do módulo é o que os outros podem usar; as subpastas são internas. O Spring Modulith confere isso nos testes.

| Módulo | O quê |
|---|---|
| `automation` | Automações, palavras-chave e textos |
| `meta` | Único módulo que conhece a Meta: cliente da Graph API, conta conectada, token e busca de posts |
| `jobs` | Fila numa tabela do Postgres (`FOR UPDATE SKIP LOCKED`), worker, retry e dead-letter |
| `tenancy` | Tenants. Por enquanto o tenant é sempre a SyncForge |
| `common` | Tratamento de erros e configuração global |
| `engagement` | Comentários recebidos, decisão de quem recebe a DM, envio da DM e da resposta no comentário, números da Visão geral |
| `leads` | Quem pediu a DM de cada automação e de onde veio; garante a regra da primeira vez |
| `notifications` | *(planejado)* Avisos de token expirando e taxa de falha alta |
| `admin` | *(planejado)* Endpoints internos: saúde do token, eventos e falhas |

Dentro de cada módulo, as camadas ficam em subpastas, só as necessárias:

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

O design, os planos de cada fase e o guia de configuração da Meta ficam na pasta `docs/`, que não vai para o Git.

## Como rodar

**Pré-requisitos:** Docker com Compose. Para desenvolver sem Docker: Java 25 e Node 22.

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

### Testes

```bash
cd api && ./mvnw verify   # usa Testcontainers, precisa de Docker
cd web && npm test
```

O painel também tem `npm run lint`, `npm run typecheck` e `npm run format:check`.

## Variáveis de ambiente

| Variável | Onde | O quê |
|---|---|---|
| `DB_USER`, `DB_PASSWORD` | `api/.env`, `.env.prod` | Usuário e senha do Postgres |
| `TOKEN_ENCRYPTION_KEY` | `api/.env`, `.env.prod` | Chave que criptografa o token da Meta no banco (`openssl rand -base64 32`) |
| `META_APP_ID` | `api/.env`, `.env.prod` | ID do app da Meta, para o botão "Conectar Instagram" |
| `META_LOGIN_CONFIG_ID` | `api/.env`, `.env.prod` | ID da configuração de login unificado (token de usuário do sistema) |
| `META_OAUTH_REDIRECT_URI` | `api/.env` | Endereço público HTTPS da API terminando em `/oauth/meta/callback`. Em produção é montado a partir do `SITE_ADDRESS` |
| `PANEL_URL` | `api/.env` | Para onde o navegador volta depois do login. Em produção, `https://SITE_ADDRESS` |
| `META_IG_USER_ID`, `META_IG_USERNAME` | `api/.env`, `.env.prod` | Conta do Instagram por token manual, só para desenvolvimento |
| `META_ACCESS_TOKEN`, `META_TOKEN_ISSUED_AT` | `api/.env`, `.env.prod` | Token manual e quando foi gerado, em UTC |
| `API_INTERNAL_URL` | `web/.env.local` | URL da API vista pelo servidor do Next |
| `META_APP_SECRET` | `api/.env`, `.env.prod` | Chave secreta do app da Meta: assina cada aviso do webhook e entra na troca do código do login |
| `META_WEBHOOK_VERIFY_TOKEN` | `api/.env`, `.env.prod` | Senha que você inventa e repete no painel da Meta ao configurar o webhook |
| `SITE_ADDRESS` | `.env.prod` | Domínio do painel e do webhook |
| `BASIC_AUTH_USER`, `BASIC_AUTH_HASH` | `.env.prod` | Login do painel em produção |

A `TOKEN_ENCRYPTION_KEY` de `api/.env.example` é pública e serve só para desenvolvimento.

## Conta do Instagram

O app da Meta usa a **API do Instagram com login unificado** (`graph.facebook.com`), a única disponível para apps novos.

A conta entra pelo botão **Conectar Instagram**, na tela Conta do painel: você faz o login na tela oficial da Meta, libera a conta da SyncForge e volta para o painel com a conta conectada. O token que volta é o de usuário do sistema, que não vence. Ele é gravado criptografado; em seguida o sistema busca os posts e inscreve a conta nos avisos de comentário.

Para o botão funcionar:

1. No painel da Meta, em Instagram → Configuração da API com login unificado → seção 1, crie a configuração (token de usuário do sistema, expiração "Nunca") e cadastre como URL de redirecionamento o endereço público da API terminando em `/oauth/meta/callback`.
2. Preencha `META_APP_ID`, `META_APP_SECRET`, `META_LOGIN_CONFIG_ID` e `META_OAUTH_REDIRECT_URI` (o mesmo endereço do passo 1) em `api/.env` e recrie a API com `docker compose up -d api`. Um `docker compose restart` não lê as variáveis novas.

O endereço de retorno precisa ser HTTPS e público, como o do webhook. No desenvolvimento, use o mesmo túnel do webhook e atualize os dois endereços quando ele mudar. O link de login vale por 10 minutos e uma vez só.

Se a Meta derrubar o token (app removido da conta, conta movida de portfólio), a busca de posts percebe, o painel mostra a conta como desconectada e basta clicar em **Conectar de novo**.

**Token manual, só para desenvolvimento:** as quatro variáveis `META_IG_USER_ID`, `META_IG_USERNAME`, `META_ACCESS_TOKEN` e `META_TOKEN_ISSUED_AT` ainda conectam a conta com um token gerado no painel da Meta. Um token mais antigo que o do banco é ignorado, então reiniciar não desfaz uma conexão feita pelo botão.

### Webhook de comentários

A Meta só avisa um endereço HTTPS público, então isto vale para o servidor (ou um túnel), não para o `localhost`.

1. Preencha `META_APP_SECRET` (painel da Meta → Configurações do app → Básico → Chave secreta do app) e `META_WEBHOOK_VERIFY_TOKEN` (uma senha sua, por exemplo `openssl rand -hex 16`) e suba de novo.
2. No painel da Meta, em Instagram → Configuração da API com login unificado → Configurar webhooks: URL de callback `https://seu-dominio/webhooks/meta`, "Verificar token" igual a `META_WEBHOOK_VERIFY_TOKEN`, e assine o campo `comments`.
3. Reinicie o worker (`docker compose restart worker`). Ao subir, ele inscreve a conta nos avisos de comentário; o mesmo acontece sempre que a conta é conectada.

A conta do Instagram precisa ser pública. O token precisa das permissões `instagram_basic`, `instagram_manage_comments` e `instagram_manage_messages`.

O que acontece com cada comentário fica em `comment_events`, `leads`, `private_replies`, `public_replies` e `message_logs`: até a tela de leads existir, só se vê no banco.

## Painel

O menu lateral leva às três telas e mostra, no rodapé, se a conta do Instagram está conectada. Clicar nela abre a tela **Conta** (`/conta`), com o botão Conectar Instagram.

- **Visão geral** (`/`): DMs enviadas, pessoas alcançadas, automações ativas e falhas em 7, 30 ou 90 dias, comparadas com o período anterior; DMs por dia e um gráfico por automação. Fica zerada até as DMs começarem a sair.
- **Posts** (`/posts`): os posts da conta, buscados ao conectar, de hora em hora e pelo botão "Atualizar posts". Clique em um para criar a automação em 4 etapas: post, palavra, mensagem (texto livre, com link e WhatsApp opcionais, e até 3 respostas no comentário) e revisão.
- **Automações:** todas as configurações, com o botão de ativar ou pausar. Uma automação vale para posts escolhidos ou para todos; a do post específico tem prioridade.

A busca de posts e o envio das DMs rodam no worker, então ele precisa estar no ar.

## Produção

Só o Caddy fica exposto. Ele cuida do HTTPS e pede senha em tudo, menos no webhook (`/webhooks/meta`) e nas páginas públicas (`/privacidade`, `/termos`, `/exclusao-de-dados`).

```bash
cp .env.prod.example .env.prod   # preencha os valores
docker compose -f compose.prod.yaml --env-file .env.prod up --build -d
scripts/smoke-proxy.sh https://seu-dominio usuario senha
```

Depois de mudar o `.env.prod`, rode o mesmo `up` de novo. Se mudar só o `deploy/Caddyfile`, reinicie o serviço `caddy`.

Guarde uma cópia de `TOKEN_ENCRYPTION_KEY`: sem ela o token gravado não pode ser lido.

## Licença

[MIT](LICENSE).

---

## English

Instagram comment-to-DM automation built on Meta's official API. When someone comments a keyword on a post or reel, it sends **a single** DM to the person who commented, with the message you wrote for that automation. A product link, WhatsApp and a public reply under the comment are optional. By SyncForge.

**Contents:** [How it works](#how-it-works) · [Status](#status-1) · [Layout](#layout) · [Running](#running) · [Environment variables](#environment-variables) · [Instagram account](#instagram-account) · [Panel](#panel) · [Production](#production) · [License](#license)

### How it works

```
post comment ──► Meta webhook ──► queue (Postgres) ──► worker ──► one-time DM with your message
                                                         └──► reply on the comment (optional, after the DM)
```

1. You set up an automation in the panel, in 4 steps: post, keyword, DM message (free text, with an optional link and WhatsApp, plus an optional reply on the comment) and review.
2. Meta notifies the API through the webhook on every new comment.
3. The API puts the work on a queue stored in Postgres itself; the worker processes it with retries.
4. If the comment has the keyword and the person has not had that automation's DM yet, the worker sends the DM. If the automation has a comment reply, it goes under the comment once the DM is delivered; with more than one text, each person gets one of them at random.

### Status

| | |
|---|---|
| ✅ Done | Webhook, DM and comment reply tested with the real account (2026-12-13), account connection, post fetching, comment webhook, keyword matching, first-time rule, sending the DM and replying on the comment after it, panel with a sidebar and an overview (numbers and charts), step-by-step automation setup with DM preview, on/off switch, queue and worker, deployment with HTTPS and a password |
| 📋 Later | Leads screen, alerts for expiring tokens and failures, internal endpoints |

### Layout

| Folder | What | Stack |
|---|---|---|
| `api/` | API, Meta webhook and queue worker | Java 25, Spring Boot 4.2, Spring Modulith, PostgreSQL, Flyway |
| `web/` | Admin panel | Next.js 16, React 19, TanStack Query, nuqs, Tailwind 4, shadcn/Base UI |
| `deploy/` | Caddy configuration (production) | Caddy 2 |
| `scripts/` | Proxy smoke tests | Bash |

#### API modules

Modular monolith: each package under `com.syncforge.automation` is a module. Other modules may only use what sits at its root; subpackages are internal. Spring Modulith enforces this in the tests.

| Module | What |
|---|---|
| `automation` | Automations, keywords and texts |
| `meta` | The only module that knows Meta: Graph API client, connected account, token and post fetching |
| `jobs` | Queue in a Postgres table (`FOR UPDATE SKIP LOCKED`), worker, retries and dead-letter |
| `tenancy` | Tenants. For now the tenant is always SyncForge |
| `common` | Error handling and global configuration |
| `engagement` | Received comments, who gets the DM, sending the DM and the comment reply, and the overview numbers |
| `leads` | Who asked for each automation's DM and where they came from; enforces the first-time rule |
| `notifications` | *(planned)* Alerts for expiring tokens and high failure rates |
| `admin` | *(planned)* Internal endpoints: token health, events and failures |

Inside a module, layers live in subpackages (`controller`, `usecase`, `service`, `repository`, `entity`, `dto`, `mapper`, `client`, `worker`, `exception`, `config`), created only when needed.

The design, phase plans and Meta setup guide live in `docs/`, which is not tracked by Git.

### Running

**Requirements:** Docker with Compose. To develop without Docker: Java 25 and Node 22.

```bash
docker compose up --build          # database, API, worker and panel
```

- Panel: http://localhost:3000
- API: http://localhost:8080/actuator/health

API and database only: `cd api && docker compose up --build`
Panel only (with the API already running): `cd web && docker compose up --build`

#### Without Docker

Each block starts from the project root, in its own terminal.

```bash
# API (needs Postgres; the api compose file starts one)
cd api
cp .env.example .env
docker compose up -d db
(set -a; source .env; ./mvnw spring-boot:run)
```

```bash
# Queue worker
cd api
(set -a; source .env; SPRING_PROFILES_ACTIVE=worker PORT=8081 ./mvnw spring-boot:run)
```

```bash
# Panel
cd web
cp .env.example .env.local
npm install
npm run dev
```

#### Tests

```bash
cd api && ./mvnw verify   # uses Testcontainers, needs Docker
cd web && npm test
```

The panel also has `npm run lint`, `npm run typecheck` and `npm run format:check`.

### Environment variables

| Variable | Where | What |
|---|---|---|
| `DB_USER`, `DB_PASSWORD` | `api/.env`, `.env.prod` | Postgres user and password |
| `TOKEN_ENCRYPTION_KEY` | `api/.env`, `.env.prod` | Key that encrypts the Meta token in the database (`openssl rand -base64 32`) |
| `META_APP_ID` | `api/.env`, `.env.prod` | Meta app ID, for the "Conectar Instagram" button |
| `META_LOGIN_CONFIG_ID` | `api/.env`, `.env.prod` | ID of the Unified Login configuration (system user token) |
| `META_OAUTH_REDIRECT_URI` | `api/.env` | Public HTTPS address of the API ending in `/oauth/meta/callback`. In production it is built from `SITE_ADDRESS` |
| `PANEL_URL` | `api/.env` | Where the browser returns after login. In production, `https://SITE_ADDRESS` |
| `META_IG_USER_ID`, `META_IG_USERNAME` | `api/.env`, `.env.prod` | Instagram account through a manual token, development only |
| `META_ACCESS_TOKEN`, `META_TOKEN_ISSUED_AT` | `api/.env`, `.env.prod` | Manual token and when it was issued, in UTC |
| `API_INTERNAL_URL` | `web/.env.local` | API URL as seen by the Next server |
| `META_APP_SECRET` | `api/.env`, `.env.prod` | Meta app secret: signs every webhook notification and is used to exchange the login code |
| `META_WEBHOOK_VERIFY_TOKEN` | `api/.env`, `.env.prod` | A password you choose and repeat in Meta's dashboard when setting up the webhook |
| `SITE_ADDRESS` | `.env.prod` | Domain for the panel and the webhook |
| `BASIC_AUTH_USER`, `BASIC_AUTH_HASH` | `.env.prod` | Panel login in production |

The `TOKEN_ENCRYPTION_KEY` in `api/.env.example` is public and only meant for development.

### Instagram account

The Meta app uses the **Instagram API with Unified Login** (`graph.facebook.com`), the only one new apps can use.

The account is connected with the **Conectar Instagram** button on the panel's Conta screen: you log in on Meta's own page, allow the SyncForge account and come back to the panel with the account connected. The token that comes back is a system user token, which does not expire. It is stored encrypted; then the system fetches the posts and subscribes the account to comment notifications.

For the button to work:

1. In Meta's dashboard, under Instagram → API setup with Unified login → section 1, create the configuration (system user token, expiration "Never") and add the API's public address ending in `/oauth/meta/callback` as the redirect URL.
2. Fill in `META_APP_ID`, `META_APP_SECRET`, `META_LOGIN_CONFIG_ID` and `META_OAUTH_REDIRECT_URI` (the same address as in step 1) in `api/.env` and recreate the API with `docker compose up -d api`. `docker compose restart` does not pick up new variables.

The return address must be public HTTPS, like the webhook's. In development, use the same tunnel as the webhook and update both addresses when it changes. A login link is valid for 10 minutes and works once.

If Meta revokes the token (app removed from the account, account moved to another portfolio), the post fetch notices it, the panel shows the account as disconnected, and **Conectar de novo** brings it back.

**Manual token, development only:** the four variables `META_IG_USER_ID`, `META_IG_USERNAME`, `META_ACCESS_TOKEN` and `META_TOKEN_ISSUED_AT` still connect the account with a token generated in Meta's dashboard. A token older than the stored one is ignored, so a restart does not undo a connection made with the button.

#### Comment webhook

Meta only notifies a public HTTPS address, so this applies to the server (or a tunnel), not to `localhost`.

1. Fill in `META_APP_SECRET` (Meta dashboard → App settings → Basic → App secret) and `META_WEBHOOK_VERIFY_TOKEN` (a password of your own, e.g. `openssl rand -hex 16`) and bring the stack up again.
2. In Meta's dashboard, under Instagram → API setup with Unified login → Configure webhooks: callback URL `https://your-domain/webhooks/meta`, "Verify token" equal to `META_WEBHOOK_VERIFY_TOKEN`, and subscribe to the `comments` field.
3. Restart the worker (`docker compose restart worker`). On start it subscribes the account to comment notifications; the same happens whenever the account is connected.

The Instagram account must be public. The token needs the `instagram_basic`, `instagram_manage_comments` and `instagram_manage_messages` permissions.

What happened to each comment is stored in `comment_events`, `leads`, `private_replies`, `public_replies` and `message_logs`: until the leads screen exists, it is only visible in the database.

### Panel

The sidebar leads to the three screens and shows, at the bottom, whether the Instagram account is connected. Clicking it opens the **Conta** screen (`/conta`), with the Conectar Instagram button.

- **Visão geral** (`/`): DMs sent, people reached, active automations and failures over 7, 30 or 90 days, compared with the previous period; DMs per day and a chart per automation. It stays at zero until DMs start going out.
- **Posts** (`/posts`): the account's posts, fetched on connect, every hour and through the "Atualizar posts" button. Click one to create its automation in 4 steps: post, keyword, message (free text, with an optional link and WhatsApp, and up to 3 comment replies) and review.
- **Automações:** every configuration, with an on/off switch. An automation covers chosen posts or all of them; the one set on a specific post wins.

Posts are fetched and DMs are sent by the worker, so it must be running.

### Production

Only Caddy is exposed. It handles HTTPS and asks for a password on everything except the webhook (`/webhooks/meta`) and the public pages (`/privacidade`, `/termos`, `/exclusao-de-dados`).

```bash
cp .env.prod.example .env.prod   # fill in the values
docker compose -f compose.prod.yaml --env-file .env.prod up --build -d
scripts/smoke-proxy.sh https://your-domain user password
```

After changing `.env.prod`, run the same `up` again. If you only change `deploy/Caddyfile`, restart the `caddy` service.

Keep a copy of `TOKEN_ENCRYPTION_KEY`: the stored token cannot be read without it.

### License

[MIT](LICENSE).
