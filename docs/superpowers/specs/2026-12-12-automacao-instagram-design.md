# Design — Automação Instagram comentário → DM (SyncForge)

Data: 12/12/2026 · Status: aguardando aprovação do Davi
Base: levantamento de requisitos v0.2 (Java + Next, produto vendável) e conversa de 12/12/2026.

> Marcações: **[Davi]** = decidido pelo Davi. **[Proposta]** = decisão de design proposta nesta conversa, corrigível. **[Construtor]** = fica a critério de quem implementar.

---

## 1. Intenção e porquê

Automação própria, na API oficial da Meta: alguém comenta uma palavra-chave num post/reel → o sistema responde publicamente no comentário e envia **uma** DM com a oferta, o link e o WhatsApp. Primeiro caso: reel do Operis com a palavra **OPERIS**.

**O robô age uma única vez por pessoa [Davi]:** só no primeiro comentário daquela pessoa com a palavra-chave. Depois disso ele não responde mais nada àquela pessoa — nem a novos comentários com a palavra, nem a mensagens no direct. A conversa a partir daí é humana, feita pelo app do Instagram.

**“Uma vez por pessoa” vale por automação [Davi]:** quem comentar em dois posts com configurações diferentes recebe a DM de cada um, porque são ofertas diferentes.

**A palavra-chave muda conforme o post [Davi]:** cada post ou reel pode ter a sua palavra, os seus textos e o seu link. Tudo isso se configura no painel; nada fica fixo no código. Ao conectar a conta, o sistema busca os posts dela para o Davi escolher em qual configurar.

Por quê:
- Não depender de ManyChat e similares.
- Virar, no futuro, um produto vendável da SyncForge (SaaS multi-tenant).

**Regra que orienta tudo [Davi]:** a *arquitetura* nasce pronta para ser produto (multi-tenant no banco, modular), mas o *foco de entrega* é deixar o sistema usável **somente para a SyncForge, vinculado ao Instagram @syncforge.company**. Nada de login, usuários ou cadastro nesta fase. A SyncForge é o tenant nº 1, criado por seed, e é o único tenant que o sistema conhece.

## 2. Objetivos, não-objetivos, anti-objetivos

**Objetivos do MVP**
1. Vincular a conta @syncforge.company (token configurado no servidor — ver §10).
2. Buscar os posts da conta ao conectar e configurar, por post, palavra-chave + variações, textos públicos e texto da DM com link/WhatsApp.
3. Receber webhooks de comentário e, no primeiro comentário da pessoa com a palavra, responder em público + DM em até ~1 minuto.
4. Painel, sem login de usuário, para o Davi e a Alessandra verem e editarem automações e verem leads, eventos e erros.
5. Submeter o app ao App Review com o fluxo funcionando.

**Não-objetivos (ficam para depois, mas a arquitetura não pode impedir)**
- Conversa automatizada depois da DM (qualificação, perguntas, botões que avançam fluxo).
- Responder pelo painel (atendimento humano é pelo app do Instagram).
- Login, usuários, papéis e tela de “Conectar Instagram” via OAuth (entram na fase de produto).
- Cadastro self-service de novos clientes, onboarding guiado, landing page de venda.
- Cobrança e aplicação de limites de plano (as tabelas existem; o uso é medido, mas não bloqueia).
- Gatilhos de story, Live, palavra-chave dentro da DM, follow gate.
- Rastreamento de clique no link (exigiria redirecionador próprio).
- RLS no Postgres (entra quando houver o 2º tenant real).

**Anti-objetivos (falha mesmo se “funcionar”)**
- Responder mais de uma vez à mesma pessoa na mesma automação, ou mandar duas DMs para o mesmo comentário.
- Qualquer dado de um tenant visível para outro.
- Automação parar em silêncio (token expirado, webhook falhando) sem o Davi saber.
- Usar qualquer coisa fora da API oficial (senha, robô de navegador).

## 3. Restrições da plataforma (Meta)

- Conta profissional, pública, com “Permitir acesso às mensagens” ligado.
- **1 resposta privada por comentário**, em até **7 dias** do comentário.
- Sem cold DM; sem 2ª mensagem para quem não respondeu (o sistema nunca manda 2ª mensagem, então isso é atendido por construção).
- Texto de mensagem ≤ **1.000 bytes UTF-8**.
- **750 respostas privadas/hora/conta**.
- Token de longa duração: **60 dias**, renovável após 24h de vida.
- Webhooks podem chegar duplicados/em lote; não confirmados são descartados após **36h**.
- Comentário do próprio dono não dispara webhook; testar com segunda conta.
- Comments exigem Advanced Access → App Review + Business Verification + app em modo Live.

## 4. Abordagens consideradas

| # | Abordagem | Trade-off | Resultado |
|---|---|---|---|
| 1 | **Monólito modular Spring Boot, fila em tabela Postgres (`FOR UPDATE SKIP LOCKED`)**, um artefato com dois perfis (api / worker) | Infra mínima (Postgres + app + Next); volume real (≤750/h/conta) é trivial para o Postgres. Se o volume explodir, troca-se a fila (isolada atrás de interface). | **Escolhida [Davi]** — “monólito mesmo, pra não complicar” |
| 2 | Mesmo monólito com Redis/RabbitMQ desde o início | Fila “definitiva”, mas mais uma peça para operar sem ganho no volume atual | Descartada |
| 3 | Serviço de ingestão de webhook separado + núcleo | Webhook sobrevive a queda do núcleo; mas 36h de retry da Meta já cobrem deploys/quedas curtas; dobra o deploy | Descartada |

Isolamento de tenant: **na aplicação** (contexto de tenant obrigatório + teste automatizado de vazamento) **[Proposta]**; RLS do Postgres como segunda camada na fase de produto.

## 5. Stack

- **Backend [Davi]:** Java **25** + Spring Boot **4.x** (última estável no momento da criação do projeto).
- **Banco [Proposta]:** PostgreSQL; migrações com **Flyway**.
- **Frontend [Davi]:** Next.js (App Router, TypeScript). Sem regra de negócio no front; só consome a API.
- **Testes [Proposta]:** JUnit 5 + Testcontainers (Postgres real) + WireMock para simular a Graph API.
- **Concorrência [Proposta]:** virtual threads habilitadas (chamadas à Graph API são I/O).
- **Fronteiras de módulo [Proposta]:** Spring Modulith para verificar dependências entre módulos em teste. Se atrapalhar com o Boot 4, o construtor pode trocar por ArchUnit ou só convenção de pacotes.
- **Infra [Proposta]:** Docker Compose numa VPS: `api`, `worker` (mesma imagem, perfil diferente), `postgres`, `web` (Next), e um reverse proxy com HTTPS automático (Caddy). Backup diário do banco.

## 6. Módulos (pacotes por domínio)

| Módulo | Responsabilidade |
|---|---|
| `tenancy` | tenants, contexto de tenant, registro de uso |
| `meta` | cliente da Graph API (timeouts, backoff, tradução dos erros da Meta), verificação de assinatura do webhook, renovação de token. **Único módulo que conhece a Meta.** |
| `automation` | CRUD de automações, palavras-chave, textos; casamento de palavra-chave |
| `engagement` | processamento de comentários: evento → casamento → regra de primeira vez → resposta pública + resposta privada, idempotência |
| `leads` | leads (quem recebeu a DM), origem, consultas do painel, métricas |
| `jobs` | fila em tabela, worker, retry, dead-letter |
| `notifications` | avisar o Davi (token expirando/desconectado, taxa de falha alta) |
| `admin` | endpoints internos: saúde dos tokens, eventos, falhas |

Regra: módulos se falam por interfaces/eventos de aplicação, nunca acessando o repositório do outro.

## 7. Multi-tenant

- `tenant_id` (UUID, NOT NULL, FK) em **todas** as tabelas de dados de cliente.
- De onde vem o tenant:
  - **Webhook/worker:** do `instagram_account` resolvido pelo ID da conta que vem no evento (`entry[].id`). Um único app da Meta e um único endpoint de webhook — já serve para vários tenants no futuro.
  - **Painel/API (nesta fase):** um componente `TenantResolver` que devolve sempre o tenant SyncForge (configurado por variável de ambiente). Na fase de produto ele passa a ler o usuário logado — é o único ponto que muda.
- Toda consulta de repositório recebe o `tenantId` explicitamente (ou via contexto obrigatório que lança erro se ausente).
- **Teste obrigatório:** com dois tenants no banco, os serviços de domínio nunca devolvem ou alteram dado de outro tenant (testado na camada de serviço, já que não há login para testar pela API).
- Tenant SyncForge e a conta @syncforge.company criados por seed.

## 8. Modelo de dados (mínimo)

Todas com `id`, `tenant_id` (exceto as globais), `created_at`, `updated_at`.

- **Global:** `tenants` (usuários, papéis, planos e assinaturas entram por migração na fase de produto)
- `usage_records` (tenant, mês, dms_enviadas, respostas_publicas)
- `instagram_accounts` (ig_user_id único global, username, token criptografado, expires_at, status: ACTIVE / EXPIRING / DISCONNECTED, último erro)
- `automations` (conta, nome, status ACTIVE/PAUSED, tipo de casamento EXACT/CONTAINS, alvo: ALL_MEDIA ou lista de media_ids, textos de resposta pública (2–3), texto da DM, link do produto, número e mensagem do WhatsApp, parâmetros UTM)
- `automation_keywords` (automação, keyword normalizada)
- `instagram_media` (conta, media_id, legenda, tipo, miniatura, permalink, publicado_em, sincronizado_em) — posts buscados da Meta para escolher no painel — **único (instagram_account_id, media_id)**
- `comment_events` (conta, comment_id, media_id, autor ig id/username, texto, recebido_em, status: RECEIVED / IGNORED / MATCHED / REPLIED / FAILED, automação casada, motivo — ex.: “sem palavra-chave”, “pessoa já atendida”, “comentário com mais de 7 dias”) — **único (instagram_account_id, comment_id)**
- `leads` (conta, automação, autor ig id, username, comentário e mídia de origem, status: PENDING / CONTACTED / FAILED / UNKNOWN / RESOLVED) — **único (automation_id, author_ig_id)**: é essa restrição que garante “uma vez por pessoa por automação”.
- `private_replies` (lead, comment_event, status: PENDING / SENDING / SENT / UNKNOWN / FAILED, tentativas, erro) — **único (comment_event_id)**
- `message_logs` (tipo: PUBLIC_REPLY / PRIVATE_REPLY, payload resumido, resultado)
- `jobs` (tipo, payload JSON, tenant, status, tentativas, run_at, locked_until, último erro)
- `webhook_payloads` (payload bruto, recebido_em) — retenção curta

Tokens: criptografados em repouso (AES-GCM com chave vinda de variável de ambiente) **[Proposta]**.

## 9. Fluxo de comentário (o sistema inteiro gira em torno dele)

1. **Webhook `POST /webhooks/meta`**: valida `X-Hub-Signature-256`; grava payload bruto; para cada comentário, insere `comment_events` (conflito no único = duplicado → ignora) e enfileira job `PROCESS_COMMENT`; responde **200** imediatamente. `GET` do mesmo caminho responde ao `hub.challenge`. Só o campo `comments` é assinado; **mensagens do direct não são assinadas nem processadas** **[Proposta]** — o robô não responde DM.
2. **Worker `PROCESS_COMMENT`**:
   - Ignora se: autor é a própria conta; comentário com mais de 7 dias; conta desconectada.
   - Normaliza texto (minúsculas, sem acento, trim) e procura automação ACTIVE da conta cujo alvo inclua a mídia. Casamento: EXACT = texto normalizado igual a alguma keyword; CONTAINS = keyword aparece como palavra inteira. Automação do post específico vence a de todos os posts **[Proposta]**; entre iguais, vale prioridade e depois criação. Sem casamento → `IGNORED`.
   - **Regra da primeira vez [Davi]:** tenta inserir o `lead` (automação, autor). Se já existir → `IGNORED` (“pessoa já atendida”), **sem resposta pública e sem DM**. Só segue quem acabou de virar lead.
3. **Resposta pública**: escolhe um dos textos (rotação aleatória) e responde ao comentário. Falha aqui não impede a DM.
4. **Resposta privada (crítico)**:
   - Cria `private_replies` em `PENDING` (único por comentário).
   - Antes da chamada, marca `SENDING`; após sucesso, `SENT`, lead `CONTACTED`, incrementa `usage_records`.
   - Erro transitório *claro* (falha de conexão antes do envio, rate limit, 5xx explícito) → volta a `PENDING` com backoff exponencial.
   - Resultado **ambíguo** (timeout após envio) → `UNKNOWN`, **sem nova tentativa automática** — não há como saber se a primeira chegou e o comentário só aceita uma.
   - Erro permanente → `FAILED` com motivo legível.
5. **Conteúdo da DM:** texto da automação com variável `{username}` + link do produto com UTM + link do WhatsApp (`wa.me`) com mensagem pré-preenchida. Validado ≤ 1.000 bytes no cadastro. Se a resposta privada aceitar botão de URL, usar botões para link e WhatsApp; senão, links no texto — **confirmado no spike**.

**Ritmo:** limite por conta configurável (padrão 700/h) controlado pelo worker antes de cada envio privado; acima disso, reagenda o job.

## 10. Vínculo da conta e tokens

- **Sem tela de OAuth nesta fase [Davi].** O token de longa duração da @syncforge.company é gerado no painel de desenvolvedor da Meta e informado ao sistema uma vez (variável de ambiente lida no primeiro start, que grava criptografado em `instagram_accounts`; ou comando de admin). A inscrição da conta no webhook é feita no spike/por script.
- **Risco a confirmar no spike:** o App Review pode exigir que o vídeo mostre o fluxo de login/permissão dentro do app. Se exigir, entra uma tela mínima “Conectar Instagram” (um botão + callback), ainda sem login de usuário.
- Qual login (Instagram Login × Login unificado/Facebook Login) e os nomes exatos das permissões são definidos no **spike** (fase 0). O módulo `meta` isola essa escolha. Como o robô não lê o direct, pedir só o necessário para comentários + envio de resposta privada.
- Job diário: renova tokens com mais de 24h de vida que expiram em menos de 10 dias; se a renovação falhar ou o token expirar → status `EXPIRING`/`DISCONNECTED`, aviso no painel e notificação.

## 11. Painel (MVP)

Next.js, **sem login de usuário [Davi]**. Telas:
1. **Conta Instagram:** status da conexão e validade do token (sem botão de conectar nesta fase).
2. **Posts:** grade com os posts da conta (miniatura, legenda, data, palavra configurada) e botão “Atualizar posts”. Clicar num post abre a configuração dele.
3. **Automações:** lista (nome, status, palavras, contadores) e formulário (palavras, tipo de casamento, mídia alvo, textos públicos, texto da DM, link, WhatsApp, UTM). Contador de bytes no campo da DM e pré-visualização da mensagem final.
4. **Leads:** lista com filtro por automação/status; detalhe com origem (post, comentário, horário) e link para o perfil no Instagram, para continuar a conversa no app.
5. **Eventos e erros:** últimos comentários recebidos e o que aconteceu com cada um (com motivo); DMs `FAILED`/`UNKNOWN` com motivo legível e ação **“marcar como resolvido”** — não existe “reenviar” **[Proposta]**.
6. **Métricas por automação:** comentários recebidos → casaram → pessoas novas → DM enviada → falhas.

**Proteção de acesso [Proposta]:** o painel e a API ficam em endereço público (o servidor precisa de HTTPS público para o webhook). Sem proteção, qualquer um que achar a URL edita as automações e vê os leads. Por isso o reverse proxy (Caddy) exige **uma senha compartilhada (HTTP Basic Auth)** em tudo, **exceto** `/webhooks/meta` e as páginas públicas de privacidade/termos/exclusão de dados. Zero código de autenticação no sistema; a senha fica no servidor. A API Java só é acessível pela rede interna do Compose e pelo proxy.

## 12. Notificações

Canal do MVP **[Proposta]**: e-mail para o endereço da SyncForge, atrás de uma interface (`Notifier`) para trocar por Telegram/WhatsApp depois. Eventos: token expirando/desconectado, taxa de falha alta. Leads novos aparecem no painel (sem notificação por lead no MVP).

## 13. Segurança, LGPD e observabilidade

- Segredos só por variáveis de ambiente; tokens criptografados em repouso.
- Assinatura validada em todo webhook; HTTPS com certificado válido.
- Guardar só o necessário: IDs da Meta, username, texto do comentário.
- Retenção **[Proposta]**: payloads brutos 30 dias (job de limpeza); leads sem prazo definido no MVP (ver pendências).
- Páginas públicas exigidas pelo App Review: política de privacidade, termos, instruções/callback de exclusão de dados (no Next).
- DM deixa claro que é mensagem automática.
- Logs estruturados (JSON) com `tenant_id`, `comment_id`, `job_id`; healthcheck; métricas via Actuator.

## 14. Testes que não podem faltar

- Casamento de palavra-chave (acentos, maiúsculas, EXACT × CONTAINS).
- Regra da primeira vez: mesma pessoa comentando a palavra 2× (inclusive em posts diferentes, e ao mesmo tempo) → uma resposta pública e uma DM só.
- Idempotência: webhook duplicado, job reprocessado, dois workers ao mesmo tempo → uma só DM.
- Regra dos 7 dias e comentário da própria conta.
- Isolamento entre tenants (§7).
- Validação de assinatura do webhook.
- Cliente da Graph API contra WireMock: sucesso, rate limit, token inválido, timeout ambíguo.

## 15. Ambientes

- **Dev:** Docker Compose local + túnel HTTPS (cloudflared ou ngrok) para receber webhooks; app da Meta em modo desenvolvimento; segunda conta do Instagram para testar.
- **Prod:** VPS com Compose e HTTPS; domínio/subdomínio a definir.

## 16. Fases

| Fase | Entrega |
|---|---|
| 0. Spike Meta | App criado; login e permissões confirmados; webhook de teste chegando via túnel; confirmar se resposta privada aceita botão de URL |
| 1. Fundação | Projeto Spring Boot + Next, módulos, Flyway, tenancy fixa na SyncForge, fila/worker, Compose com Caddy + senha, seed do tenant e da conta |
| 2A. Posts e configuração | Cliente da Graph API, busca dos posts ao conectar, cadastro de automações por post, telas de Posts e Automações |
| 2B. Comentários e DM | Webhook, casamento, regra da primeira vez, resposta pública + DM, idempotência, ritmo |
| 3. Painel | Telas de conta, leads, eventos e métricas; notificações |
| 4. Submissão Meta | Business Verification + App Review (vídeo do fluxo funcionando, páginas de política) |
| 5. Hardening | Renovação/alertas de token, limpeza de dados, testes que faltarem, deploy em produção |

As fases 4 e 5 andam em paralelo: a espera da Meta não bloqueia o hardening.

## 17. Critérios de aceite do MVP

- Primeiro comentário com a palavra-chave feito de uma segunda conta gera, em até 1 minuto, resposta pública + DM (caixa de entrada ou Solicitações) com link e WhatsApp.
- A mesma conta comentando a palavra de novo (no mesmo ou em outro post da automação) não recebe nada.
- Responder a DM não dispara nada do robô.
- Outra palavra não gera nada.
- Webhook duplicado não gera DM duplicada.
- Painel mostra o lead, a origem e o status; erros aparecem com motivo legível.
- Sem a senha, painel e API não abrem; o webhook continua recebendo eventos.
- Renovação automática de token funciona; simulação de expiração gera alerta.
- Teste de isolamento entre dois tenants passa.

## 18. Pendências (não bloqueiam as fases 0–2)

Decisões de negócio do Davi, que viram *configuração* e não mudam a arquitetura:
- Nome e domínio do produto; onde hospedar.
- Texto da DM, link e mensagem do WhatsApp do primeiro fluxo.
- Ponte temporária (ManyChat) para o reel do Operis enquanto a Meta não aprova.
- Prazo de retenção de leads.
- Modelo de preço (fase de produto).
- Empresa que aparece na Business Verification (CNPJ da SyncForge ou MEI do Davi).

## 19. Deixado ao construtor

- Organização interna de cada módulo, nomes de classes, formato exato dos DTOs.
- Biblioteca de UI do Next e estilo do painel.
- Maven ou Gradle.
- Parâmetros de backoff (desde que exponencial com teto e dead-letter).
- Detalhes do reverse proxy e do pipeline de deploy.
- Quantas contas de Instagram por tenant o modelo suporta (recomendado: N, ainda que a SyncForge use 1).
