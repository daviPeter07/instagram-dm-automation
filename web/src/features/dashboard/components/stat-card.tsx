import { useId, type ReactNode } from "react";

import { formatNumber } from "../format";

type StatCardProps = { label: string; value: number; detail?: ReactNode };

/** Um número da Visão geral, com uma linha de contexto embaixo. */
export function StatCard({ label, value, detail }: StatCardProps) {
  const id = useId();
  return (
    <section
      role="group"
      aria-labelledby={id}
      className="rounded-xl border bg-card px-5 py-4 text-card-foreground"
    >
      <h2 id={id} className="text-sm font-medium text-muted-foreground">
        {label}
      </h2>
      <p className="mt-2 text-3xl font-bold tracking-tight tabular-nums">{formatNumber(value)}</p>
      {detail && <p className="mt-1 text-xs text-muted-foreground">{detail}</p>}
    </section>
  );
}
