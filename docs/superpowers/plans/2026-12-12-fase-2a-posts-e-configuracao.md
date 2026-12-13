# Fase 2A — Posts e configuração por post

**Status:** concluída em 12/12/2026, conferida com uma Meta simulada (falta a conta real)
**Design:** [`2026-12-12-automacao-instagram-design.md`](../specs/2026-12-12-automacao-instagram-design.md), seções 1, 8, 9, 11 e 16
**Base:** [`Fase 1`](2026-12-12-fase-1-fundacao.md)

## Objetivo

Conectar a conta, ver os posts dela no painel e configurar a palavra-chave, os textos e o link de cada um. Tudo pela aplicação, sem mexer em código.

Esta fase ainda não responde comentários. Isso é a fase 2B, que usa a configuração criada aqui.

## Como vai funcionar

1. A conta é conectada (hoje, pelas variáveis `META_*`) e o sistema busca os posts e reels dela.
2. Na tela **Posts**, cada post aparece com miniatura, legenda, data e a palavra configurada, se houver.
3. Ao clicar num post, o Davi define palavra-chave e variações, respostas públicas, texto da DM, link e WhatsApp.
4. Ele vê a prévia da DM e ativa. Pode pausar ou editar quando quiser.

Posts novos aparecem sozinhos (a busca roda de hora em hora) ou na hora, pelo botão **Atualizar posts**.

## Decisões

| # | Decisão | Motivo |
|---|---|---|
| 1 | Palavra, textos e link são configurados por post, no painel **[Davi]** | — |
| 2 | Os posts são buscados ao conectar a conta **[Davi]** | — |
| 3 | Uma automação pode valer para vários posts, ou para todos | Evita repetir a configuração quando o mesmo produto tem mais de um post |
| 4 | Um post pode ter mais de uma palavra, mas duas automações ativas não podem usar a mesma palavra no mesmo post | Sem isso, não dá para saber qual DM enviar |
| 5 | A automação do post específico vence a de "todos os posts" | Permite ter uma resposta padrão e exceções |
| 6 | A mesma pessoa pode receber a DM de dois posts com configurações diferentes **[Davi]** | São ofertas diferentes; a regra de uma vez só vale dentro de cada automação |
| 7 | Post apagado no Instagram some da grade, mas a automação e os leads ficam | Não perder histórico |

## Banco (migração V4)

Tabela nova `instagram_media`, com `tenant_id`:

| Coluna | Observação |
|---|---|
| `instagram_account_id`, `media_id` | únicos juntos |
| `caption` | pode ser nula |
| `media_type` | `IMAGE`, `VIDEO`, `CAROUSEL_ALBUM` |
| `thumbnail_url`, `media_url` | podem ser nulas; atualizadas a cada busca |
| `permalink`, `published_at` | |
| `synced_at`, `removed_at` | `removed_at` preenchido quando o post some da Meta |

As tabelas `automations` e `automation_keywords` já atendem (`target`, `target_media_ids`) e não mudam.

## API

| Método e caminho | O quê |
|---|---|
| `GET /api/posts` | Posts da conta com as palavras ativas de cada um |
| `POST /api/posts/sync` | Pede uma nova busca; responde 202 |
| `GET /api/automations` · `GET /api/automations/{id}` | Lista e detalhe |
| `POST /api/automations` · `PUT /api/automations/{id}` | Cria e edita |
| `PATCH /api/automations/{id}/status` | Ativa ou pausa |

Erros de validação voltam como `ProblemDetail`, com a lista de campos, para o formulário mostrar no lugar certo. Não há exclusão de automação nesta fase: pausar resolve e preserva os leads.

## Tarefas

Cada tarefa começa pelos testes e termina com `./mvnw verify` ou `npm test` passando.

### 1. Buscar os posts da Meta (módulo `meta`)

- [x] `client/GraphApiClient`: `GET /{ig-user-id}/media`, seguindo a paginação até 500 posts. Timeout de conexão de 5s e de leitura de 15s. Endereço e versão da API por configuração.
- [x] Token enviado no cabeçalho `Authorization`, nunca na URL, para não aparecer em log ou mensagem de erro. Se a Meta só aceitar na URL, a URL é removida das exceções.
- [x] `usecase/SyncMediaUseCase`: cria, atualiza e marca como removido. Só marca removidos se a busca chegou ao fim, para uma falha no meio não esconder posts.
- [x] Job `SYNC_MEDIA`, enfileirado na mesma transação que conecta a conta, de hora em hora e pelo botão. Não enfileira se já houver um pendente.
- [x] Token inválido → conta `DISCONNECTED` com o motivo, e o job termina sem repetir. Rate limit ou erro 5xx → nova tentativa.
- [x] `package-info.java`: `meta` passa a depender de `jobs`. O módulo expõe na raiz a interface `MediaCatalog`, usada por `automation`.

Testes (WireMock): duas páginas viram todos os posts; legenda e miniatura ausentes não quebram; segunda busca atualiza sem duplicar; post ausente recebe `removed_at`; falha na segunda página não remove nada; token inválido desconecta; 429 repete; o token não aparece em `last_error`; posts de outro tenant não são tocados.

### 2. Cadastro de automações (módulo `automation`)

- [x] `entity`, `repository`, `dto`, `mapper`, um caso de uso por ação e os primeiros `controller` do projeto.
- [x] `service/KeywordNormalizer`: minúsculas, sem acento, sem espaço nas pontas. A fase 2B usa o mesmo para comparar comentários.
- [x] `service/DirectMessageComposer`: monta a DM final (texto, link com UTM, link `wa.me`). Também será usado no envio, para a prévia ser igual ao que a pessoa recebe.
- [x] Validações: 1 a 10 palavras; 1 a 3 respostas públicas; link `https`; WhatsApp só com dígitos, com DDI; posts escolhidos existem na conta; regra 4 das decisões; **mensagem final** de até 1.000 bytes, contando `{username}` com 30 caracteres, o máximo do Instagram.

Testes: `Operís ` e `OPERIS` são a mesma palavra; mensagem com emoji medida em bytes; 1.000 bytes passa e 1.001 não; conflito de palavra no mesmo post é recusado e em posts diferentes é aceito; automação pausada não gera conflito, mas ativá-la sim; UTM preserva parâmetros que o link já tinha; tenant A não lê nem altera automação do tenant B.

### 3. Telas (módulo `web`)

- [x] **Posts:** grade com miniatura, legenda, data e selo com a palavra ou "sem automação". Filtro por configurados, na URL com `nuqs`. Botão **Atualizar posts**.
- [x] **Configurar post:** formulário com `react-hook-form` + `zod`, contador de bytes e prévia da DM. Salvar como pausada ou já ativa.
- [x] **Automações:** lista com nome, posts, palavras e botão de ativar ou pausar.
- [x] Estados de vazio, carregando, erro e conta desconectada, cada um dizendo o que fazer.
- [x] As chamadas passam pelo servidor do Next (`web/src/app/api/[...path]/route.ts`), que só repassa `posts` e `automations`. Post sem miniatura mostra um ícone e o link para o Instagram.

Testes: formulário mostra o erro da API no campo certo; contador conta bytes, não letras; post sem miniatura não quebra a grade.

### 4. Conferência final

- [x] Subir a pilha com uma Meta simulada (WireMock), conectar, ver os posts, configurar dois com palavras diferentes e conferir no banco.
- [x] `smoke-proxy.sh` continua passando: posts e automações não abrem sem senha.
- [x] README e este documento atualizados.

## Resultado

- API: 102 testes. Painel: 22 testes, mais lint e typecheck.
- Pilha de produção completa, em navegador real: conectar, ver os posts, configurar dois com palavras diferentes, tentar repetir uma palavra, pausar, atualizar os posts e vencer o token. `smoke-proxy.sh` passou nas 9 verificações e o token não apareceu nos logs.
- Uma revisão independente apontou sete pontos menores. Foram corrigidos: busca antiga escondendo post novo, consultas sem `tenant_id`, aviso falso de post apagado, post apagado que não saía da automação, tela consultando sem parar e ativação sem o campo `active`.

### Ficou para depois

- **Duas abas abertas:** salvar um formulário antigo sobrescreve o que mudou na outra aba, inclusive reativando uma automação pausada. Duas criações no mesmo instante também podem repetir uma palavra. Resolver com controle de versão antes de ter mais de uma pessoa usando o painel.
- **Requisição malformada** (JSON inválido) recebe uma mensagem genérica. O painel não envia isso.

## Fase 2B, na sequência

Webhook com assinatura, casamento da palavra, regra da primeira vez, resposta pública, DM e limite por hora. Ganha plano próprio depois desta.

## A confirmar no spike da Meta

Consultei a documentação oficial em 12/12/2026. Estes pontos ela não deixa claros, e os testes com Meta simulada não respondem:

1. **Legenda do post.** Consta como disponível só no login via Facebook. No login via Instagram talvez venha vazia; nesse caso a grade mostra miniatura e data.
2. **Precisa de App Review para uso próprio?** Uma página diz que o acesso padrão basta para contas próprias adicionadas ao app; outra pede acesso avançado para o webhook de comentários. Se o padrão bastar, a SyncForge pode usar o sistema antes da aprovação da Meta.
3. **Formato do webhook.** A documentação mostra dois formatos diferentes. Guardar um exemplo real.
4. **Botão de link na resposta privada.** A página não menciona. Até confirmar, os links vão no texto.
5. **Limite de 750 respostas privadas por hora.** Não aparece na página de respostas privadas.
