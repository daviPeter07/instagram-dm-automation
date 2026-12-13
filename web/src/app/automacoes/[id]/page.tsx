import type { Metadata } from "next";

import { AutomationEditor } from "@/features/automations/components/automation-editor";

export const metadata: Metadata = { title: "Editar automação" };

type Props = { params: Promise<{ id: string }> };

export default async function EditAutomationPage({ params }: Props) {
  const { id } = await params;
  return <AutomationEditor key={id} id={id} />;
}
