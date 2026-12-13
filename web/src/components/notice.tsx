import type { ReactNode } from "react";

import { cn } from "@/lib/utils";

type NoticeProps = {
  title: string;
  children?: ReactNode;
  action?: ReactNode;
  tone?: "info" | "error";
};

/** Estados de vazio, erro e aviso: o que aconteceu e o que fazer. */
export function Notice({ title, children, action, tone = "info" }: NoticeProps) {
  return (
    <div
      role={tone === "error" ? "alert" : "status"}
      className={cn(
        "flex flex-wrap items-center justify-between gap-4 rounded-lg px-5 py-4",
        tone === "error" ? "bg-destructive/10" : "bg-secondary text-secondary-foreground",
      )}
    >
      <div className="max-w-[70ch]">
        <p className={cn("font-semibold", tone === "error" && "text-destructive")}>{title}</p>
        {children && <div className="mt-1 text-sm">{children}</div>}
      </div>
      {action}
    </div>
  );
}
