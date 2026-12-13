import type { Metadata } from "next";
import { Suspense } from "react";

import { AutomationList } from "@/features/automations/components/automation-list";

export const metadata: Metadata = { title: "Automações" };

export default function AutomationsPage() {
  return (
    <Suspense>
      <AutomationList />
    </Suspense>
  );
}
