"use client";

import { Area, AreaChart, CartesianGrid, XAxis, YAxis } from "recharts";

import {
  type ChartConfig,
  ChartContainer,
  ChartTooltip,
  ChartTooltipContent,
} from "@/components/ui/chart";

import { fullDay, shortDay } from "../format";
import type { Day } from "../types";

const config = {
  dmsSent: { label: "DMs enviadas", color: "var(--chart-1)" },
  failures: { label: "Falhas", color: "var(--chart-3)" },
} satisfies ChartConfig;

/** DMs enviadas por dia; as falhas aparecem como uma linha fina embaixo. */
export function DmsChart({ daily }: { daily: Day[] }) {
  return (
    <ChartContainer config={config} className="aspect-auto h-64 w-full">
      <AreaChart data={daily} margin={{ left: 0, right: 8, top: 8 }}>
        <defs>
          <linearGradient id="dms-fill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="var(--color-dmsSent)" stopOpacity={0.35} />
            <stop offset="100%" stopColor="var(--color-dmsSent)" stopOpacity={0.02} />
          </linearGradient>
        </defs>
        <CartesianGrid vertical={false} />
        <XAxis
          dataKey="date"
          tickLine={false}
          axisLine={false}
          tickMargin={8}
          minTickGap={24}
          tickFormatter={shortDay}
        />
        <YAxis allowDecimals={false} tickLine={false} axisLine={false} width={32} />
        <ChartTooltip
          content={<ChartTooltipContent labelFormatter={(value) => fullDay(String(value))} />}
        />
        <Area
          dataKey="dmsSent"
          type="monotone"
          stroke="var(--color-dmsSent)"
          strokeWidth={2}
          fill="url(#dms-fill)"
        />
        <Area
          dataKey="failures"
          type="monotone"
          stroke="var(--color-failures)"
          strokeWidth={1.5}
          strokeDasharray="4 3"
          fill="transparent"
        />
      </AreaChart>
    </ChartContainer>
  );
}
