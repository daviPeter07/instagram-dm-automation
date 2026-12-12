# Fase 1 (Fundação)

**Status:** implementada em 12/12/2026.
**Design:** [`2026-12-12-automacao-instagram-design.md`](../specs/2026-12-12-automacao-instagram-design.md)

Este documento registra o que a fase 1 entregou, as decisões tomadas e o que a fase 2 precisa saber.

## O que foi entregue

| Entrega | Onde |
|---|---|
| Fila em tabela, com nova tentativa e descarte | módulo `jobs` |
| Worker, no mesmo artefato com o perfil `worker` | `jobs/worker` |
| Token da Meta criptografado no banco | `meta/service/TokenCipher` |
| Conta @syncforge.company criada a partir das variáveis `META_*` | `meta/config/InstagramAccountSeeder` |
| Fronteiras entre módulos conferidas em teste | `ModularityTests` |
| Produção com Caddy, HTTPS e senha | `compose.prod.yaml`, `deploy/Caddyfile` |
| Teste do que abre com e sem senha | `scripts/smoke-proxy.sh` |

## Decisões

1. **Spring Modulith [Davi].** Cada pacote em `com.syncforge.automation` é um módulo. A raiz é a parte pública; as subpastas são internas. As dependências de `tenancy`, `jobs` e `meta` são declaradas no `package-info.java`. A fila continua sendo a tabela `jobs`, sem o registro de eventos do Modulith.
2. **Camadas dentro de cada módulo [Davi].** `controller`, `usecase`, `service`, `repository`, `entity`, `dto`, `mapper` e `config`, só as necessárias. Ainda não há `controller` porque esta fase não tem endpoint próprio; o primeiro é o webhook, na fase 2.
3. **Banco por Hibernate/Spring Data [Davi].** Sem SQL escrito à mão fora das migrações. O `FOR UPDATE SKIP LOCKED` da fila é gerado pelo Hibernate.
4. **A conta do Instagram mora no módulo `meta`**, que é o dono do token e da renovação.
5. **Trocar o token = mudar as variáveis e recriar a API.** Um token do ambiente mais antigo que o do banco é ignorado. Assim um restart não desfaz uma renovação automática.
6. **Compose de produção em arquivo próprio**, para o banco e a API não herdarem as portas abertas do compose de desenvolvimento.
7. **Páginas públicas só aceitam `GET` e `HEAD` sem senha** (`/privacidade`, `/termos`, `/exclusao-de-dados`). O Next encaminha Server Actions entre rotas, então um `POST` liberado ali permitiria usar o painel sem senha.

## Como a fila se comporta

- `JobQueue.enqueue` exige uma transação aberta: o job e o dado que o originou são gravados juntos, ou nenhum é.
- Falha → nova tentativa em 30s, 1min, 2min... até o teto de 1h. Depois de 8 tentativas (cerca de 1 hora) o job vira `DEAD`.
- Se o worker morrer, o job volta para a fila quando o lease de 5 minutos vence.
- Se um worker lento terminar depois de perder o lease, o resultado dele é descartado.

| Propriedade | Padrão |
|---|---|
| `app.worker.enabled` | `false` (`true` no perfil `worker`) |
| `app.worker.poll-interval` | `1s` |
| `app.worker.concurrency` | `10` |
| `app.worker.lease` | `5m` |
| `app.worker.release-interval` | `30s` |

## O que a fase 2 precisa saber

- **Para processar comentários**, crie um `JobHandler` com `type()` igual a `PROCESS_COMMENT`. O worker o encontra sozinho.
- **Um job pode rodar mais de uma vez.** Se o handler encontrar `private_replies` em `SENDING`, deve marcar `UNKNOWN` e **não reenviar**: não há como saber se a DM saiu.
- **O handler precisa terminar antes do lease de 5 minutos**, somando todos os timeouts da Graph API.
- **O limite de 700 DMs por hora** usa `JobOutcome.Postpone`, que reagenda sem gastar tentativa.
- **A mensagem de uma exceção vai para `jobs.last_error`.** Não pode conter o token.
- **Webhooks e jobs não usam o `TenantResolver`.** O tenant vem da conta ou do próprio job.
- **O `smoke-proxy.sh` espera que `/webhooks/meta` responda JSON com o caminho.** Hoje é um 404 da API; ajuste o teste quando o endpoint existir.

## O que ficou para depois

- Renovação do token, alertas, limpeza de `jobs` e `webhook_payloads`, backup diário do banco e deploy na VPS: fase 5.

## Depende do Davi

- **Spike da Meta (fase 0):** fornece `META_IG_USER_ID` e o token.
- **Domínio e VPS:** só para o deploy real.
