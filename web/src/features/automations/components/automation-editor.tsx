"use client";

import { LinkButton } from "@/components/link-button";
import { PageHeader } from "@/components/page-header";
import { Notice } from "@/components/notice";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";

import { useAutomation } from "../hooks";
import { toForm } from "../schema";
import { AutomationForm } from "./automation-form";

export function AutomationEditor({ id }: { id: string }) {
  const { data, error } = useAutomation(id);

  if (error && !data) {
    return (
      <Notice
        tone="error"
        title="Não foi possível abrir a automação"
        action={
          <LinkButton href="/automacoes" variant="outline">
            Ver automações
          </LinkButton>
        }
      >
        {errorMessage(error)}
      </Notice>
    );
  }
  if (!data) return <Skeleton className="h-96" role="status" aria-label="Carregando automação" />;

  const [mediaId] = data.mediaIds;
  return (
    <div className="space-y-8">
      <PageHeader
        title={data.name}
        actions={
          mediaId && (
            <LinkButton href={`/automacoes/nova?post=${mediaId}`} variant="outline">
              Criar outra para este post
            </LinkButton>
          )
        }
      />
      <AutomationForm id={id} initialValues={toForm(data)} />
    </div>
  );
}
