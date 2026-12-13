"use client";

import { parseAsNumberLiteral, useQueryState } from "nuqs";
import type { ReactNode } from "react";

import { Notice } from "@/components/notice";
import { PageHeader } from "@/components/page-header";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { useAutomations } from "@/features/automations/hooks";
import { errorMessage } from "@/lib/api/problem";

import { formatChange } from "../format";
import { useDashboard } from "../hooks";
import { type DashboardResponse, PERIODS } from "../types";
import { AutomationsChart } from "./automations-chart";
import { DmsChart } from "./dms-chart";
import { StatCard } from "./stat-card";

const periodParam = parseAsNumberLiteral(PERIODS).withDefault(30);

export function DashboardScreen() {
  const [days, setDays] = useQueryState("periodo", periodParam);
  const { data, error, refetch } = useDashboard(days);
  const { data: automations } = useAutomations();

  const names = new Map(automations?.map((automation) => [automation.id, automation.name]));
  const activeAutomations = automations?.filter((automation) => automation.active).length;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Visão geral"
        description="O que as automações fizeram no período."
        actions={
          <div role="group" aria-label="Período" className="flex rounded-lg border bg-card p-0.5">
            {PERIODS.map((period) => (
              <Button
                key={period}
                size="sm"
                variant={period === days ? "default" : "ghost"}
                aria-pressed={period === days}
                onClick={() => setDays(period)}
              >
                {period} dias
              </Button>
            ))}
          </div>
        }
      />

      {error && !data ? (
        <Notice
          tone="error"
          title="Não foi possível carregar a Visão geral"
          action={
            <Button variant="outline" size="lg" onClick={() => refetch()}>
              Tentar de novo
            </Button>
          }
        >
          {errorMessage(error)}
        </Notice>
      ) : (
        <>
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            {data ? (
              <>
                <StatCard
                  label="DMs enviadas"
                  value={data.totals.dmsSent}
                  detail={formatChange(data.totals.dmsSent, data.previous.dmsSent)}
                />
                <StatCard
                  label="Pessoas alcançadas"
                  value={data.totals.peopleReached}
                  detail={formatChange(data.totals.peopleReached, data.previous.peopleReached)}
                />
                <StatCard label="Automações ativas" value={activeAutomations ?? 0} detail="agora" />
                <StatCard
                  label="Falhas"
                  value={data.totals.failures}
                  detail={formatChange(data.totals.failures, data.previous.failures)}
                />
              </>
            ) : (
              [0, 1, 2, 3].map((key) => <Skeleton key={key} className="h-28 rounded-xl" />)
            )}
          </div>

          {!data ? (
            <Skeleton className="h-80 rounded-xl" role="status" aria-label="Carregando gráficos" />
          ) : isEmpty(data) ? (
            <Notice title="Nenhuma DM neste período">
              Os números aparecem quando alguém comentar a palavra num post.
            </Notice>
          ) : (
            <div className="grid gap-3 lg:grid-cols-5">
              <Panel title="DMs enviadas por dia" className="lg:col-span-3">
                <DmsChart daily={data.daily} />
              </Panel>
              <Panel title="Por automação" className="lg:col-span-2">
                {data.byAutomation.length ? (
                  <AutomationsChart
                    rows={data.byAutomation.map((row) => ({
                      ...row,
                      name: names.get(row.automationId) ?? "Automação removida",
                    }))}
                  />
                ) : (
                  <p className="text-sm text-muted-foreground">
                    Nenhuma automação agiu neste período.
                  </p>
                )}
              </Panel>
            </div>
          )}
        </>
      )}
    </div>
  );
}

function isEmpty({ totals }: DashboardResponse) {
  return totals.dmsSent + totals.failures + totals.matchedComments === 0;
}

function Panel({
  title,
  className,
  children,
}: {
  title: string;
  className?: string;
  children: ReactNode;
}) {
  return (
    <section className={`rounded-xl border bg-card p-5 ${className ?? ""}`}>
      <h2 className="mb-4 font-semibold tracking-tight">{title}</h2>
      {children}
    </section>
  );
}
