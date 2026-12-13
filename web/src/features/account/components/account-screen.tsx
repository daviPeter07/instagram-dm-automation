"use client";

import { parseAsString, parseAsStringLiteral, useQueryState } from "nuqs";

import { Notice } from "@/components/notice";
import { PageHeader } from "@/components/page-header";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { formatMoment } from "@/features/posts/format";
import { useAccount } from "@/features/posts/hooks";
import { errorMessage } from "@/lib/api/problem";

import { ConnectButton } from "./connect-button";

const outcomes = ["conectado", "cancelado", "erro"] as const;

const reasons: Record<string, string> = {
  "link-vencido":
    "O link de login vale por 10 minutos e uma vez só. Clique em Conectar Instagram para começar de novo.",
  "meta-recusou":
    "A Meta não aceitou o login. Tente de novo; se continuar, confira o ID da configuração e o endereço de retorno no painel da Meta.",
  "sem-conta":
    "O login terminou sem nenhuma conta profissional do Instagram liberada. Na tela da Meta, marque a conta da SyncForge.",
  "conta-de-outro": "Essa conta do Instagram já está ligada a outro cliente do sistema.",
  "nao-configurado":
    "Faltam variáveis no servidor: META_APP_ID, META_APP_SECRET, META_LOGIN_CONFIG_ID ou META_OAUTH_REDIRECT_URI.",
  "nao-gravou":
    "A Meta liberou a conta, mas o sistema não conseguiu gravá-la. Veja o log da API e tente de novo.",
  api: "O painel não conseguiu falar com a API. Tente de novo em instantes.",
};
const unknownReason = "Algo deu errado no caminho. Tente de novo.";

export function AccountScreen() {
  const [outcome] = useQueryState("instagram", parseAsStringLiteral(outcomes));
  const [reason] = useQueryState("motivo", parseAsString);
  const { data: account, isPending, error, refetch } = useAccount();

  return (
    <div className="space-y-6">
      <PageHeader title="Conta" description="A conta do Instagram que responde os comentários." />

      {outcome === "conectado" && (
        <Notice title="Instagram conectado">Os posts aparecem em Posts em alguns segundos.</Notice>
      )}
      {outcome === "cancelado" && (
        <Notice title="Login cancelado">
          Nada mudou. Clique em Conectar Instagram quando quiser.
        </Notice>
      )}
      {outcome === "erro" && (
        <Notice tone="error" title="Não foi possível conectar">
          {(reason && reasons[reason]) || unknownReason}
        </Notice>
      )}

      {isPending ? (
        <Skeleton className="h-24 rounded-lg" aria-label="Carregando a conta" />
      ) : error ? (
        <Notice
          tone="error"
          title="Não foi possível carregar a conta"
          action={
            <Button variant="outline" size="lg" onClick={() => refetch()}>
              Tentar de novo
            </Button>
          }
        >
          {errorMessage(error)}
        </Notice>
      ) : !account ? (
        <Notice title="Nenhuma conta conectada" action={<ConnectButton />}>
          Entre com a conta profissional do Instagram da SyncForge. Você faz o login na tela oficial
          da Meta e volta para cá.
        </Notice>
      ) : !account.connected ? (
        <Notice
          tone="error"
          title="A conta do Instagram foi desconectada"
          action={<ConnectButton again />}
        >
          {account.lastError && <p>{account.lastError}</p>}
          <p>Conecte de novo para voltar a responder os comentários de @{account.username}.</p>
        </Notice>
      ) : (
        <section
          aria-label="Conta conectada"
          className="flex flex-wrap items-center justify-between gap-4 rounded-lg border px-5 py-4"
        >
          <div className="min-w-0">
            <p className="truncate text-lg font-semibold">@{account.username}</p>
            <p className="text-sm text-muted-foreground">Conectada e recebendo comentários</p>
            {account.lastSyncedAt && (
              <p className="text-sm text-muted-foreground">
                Posts atualizados em {formatMoment(account.lastSyncedAt)}
              </p>
            )}
          </div>
          <div className="grid justify-items-end gap-1">
            <ConnectButton again variant="outline" />
            <p className="max-w-[32ch] text-right text-xs text-muted-foreground">
              Use se trocou a senha do Instagram ou quer liberar outra conta.
            </p>
          </div>
        </section>
      )}
    </div>
  );
}
