import type { Metadata } from "next";

import { AutomationForm } from "@/features/automations/components/automation-form";
import { emptyForm } from "@/features/automations/schema";

export const metadata: Metadata = { title: "Nova automação" };

type Props = { searchParams: Promise<{ post?: string | string[] }> };

export default async function NewAutomationPage({ searchParams }: Props) {
  const { post } = await searchParams;
  const mediaId = Array.isArray(post) ? post[0] : post;

  return (
    <div className="space-y-8">
      <h1 className="text-2xl font-bold tracking-tight">Nova automação</h1>
      <AutomationForm key={mediaId} initialValues={emptyForm(mediaId)} />
    </div>
  );
}
