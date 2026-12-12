import { Activity, AtSign, MessageSquareText, Users } from "lucide-react";

import { StatusBadge } from "@/components/status-badge";
import { getApiHealth } from "@/lib/api/health";

export const dynamic = "force-dynamic";

const sections = [
  {
    title: "Conta Instagram",
    description: "Status da conexão e validade do token.",
    icon: AtSign,
  },
  { title: "Automações", description: "Palavras-chave, textos e DM.", icon: MessageSquareText },
  { title: "Leads", description: "Quem recebeu a DM e de onde veio.", icon: Users },
  { title: "Eventos e erros", description: "O que aconteceu com cada comentário.", icon: Activity },
];

export default async function HomePage() {
  const health = await getApiHealth();

  return (
    <main className="mx-auto flex min-h-dvh max-w-5xl flex-col gap-8 px-6 py-10">
      <header className="flex items-center justify-between border-b pb-6">
        <div>
          <p className="text-sm font-semibold tracking-wide text-primary uppercase">SyncForge</p>
          <h1 className="text-2xl font-semibold">Automação comentário → DM</h1>
        </div>
        <div className="flex items-center gap-2 text-sm text-muted-foreground">
          API <StatusBadge status={health.status} />
        </div>
      </header>

      <section className="grid gap-4 sm:grid-cols-2">
        {sections.map(({ title, description, icon: Icon }) => (
          <article key={title} className="rounded-xl border bg-card p-5">
            <Icon className="mb-3 size-5 text-primary" aria-hidden />
            <h2 className="font-medium">{title}</h2>
            <p className="text-sm text-muted-foreground">{description}</p>
            <p className="mt-3 text-xs text-muted-foreground">Em construção</p>
          </article>
        ))}
      </section>
    </main>
  );
}
