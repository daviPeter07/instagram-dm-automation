"use client";

import { Bar, BarChart, CartesianGrid, XAxis, YAxis } from "recharts";

import {
  type ChartConfig,
  ChartContainer,
  ChartLegend,
  ChartLegendContent,
  ChartTooltip,
  ChartTooltipContent,
} from "@/components/ui/chart";

import type { AutomationActivity } from "../types";

const config = {
  matchedComments: { label: "Comentários com a palavra", color: "var(--chart-2)" },
  dmsSent: { label: "DMs enviadas", color: "var(--chart-1)" },
} satisfies ChartConfig;

type Row = AutomationActivity & { name: string };

/** Uma linha por automação: quantos comentários tinham a palavra e quantas DMs saíram. */
export function AutomationsChart({ rows }: { rows: Row[] }) {
  return (
    <ChartContainer
      config={config}
      className="aspect-auto w-full"
      style={{ height: 56 + rows.length * 44 }}
    >
      <BarChart data={rows} layout="vertical" margin={{ left: 0, right: 16 }} barGap={2}>
        <CartesianGrid horizontal={false} />
        <XAxis type="number" allowDecimals={false} tickLine={false} axisLine={false} />
        <YAxis
          type="category"
          dataKey="name"
          tickLine={false}
          axisLine={false}
          width={120}
          tickFormatter={(name: string) => (name.length > 16 ? `${name.slice(0, 15)}…` : name)}
        />
        <ChartTooltip content={<ChartTooltipContent />} />
        <ChartLegend content={<ChartLegendContent />} />
        <Bar dataKey="matchedComments" fill="var(--color-matchedComments)" radius={4} />
        <Bar dataKey="dmsSent" fill="var(--color-dmsSent)" radius={4} />
      </BarChart>
    </ChartContainer>
  );
}
