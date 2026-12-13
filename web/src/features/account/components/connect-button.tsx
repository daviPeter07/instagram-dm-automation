import { LinkButton } from "@/components/link-button";

type ConnectButtonProps = { again?: boolean; variant?: "default" | "outline" };

/** Leva até a tela de login da Meta. Sem prefetch: cada clique cria um link de login novo. */
export function ConnectButton({ again = false, variant }: ConnectButtonProps) {
  return (
    <LinkButton href="/conta/conectar" prefetch={false} variant={variant}>
      {again ? "Conectar de novo" : "Conectar Instagram"}
    </LinkButton>
  );
}
