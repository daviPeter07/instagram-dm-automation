import type { Metadata } from "next";
import { Suspense } from "react";

import { DashboardScreen } from "@/features/dashboard/components/dashboard-screen";

export const metadata: Metadata = { title: "Visão geral" };

export default function OverviewPage() {
  return (
    <Suspense>
      <DashboardScreen />
    </Suspense>
  );
}
